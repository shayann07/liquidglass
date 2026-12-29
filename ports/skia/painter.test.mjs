import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFile, mkdir, writeFile} from 'node:fs/promises';
import CanvasKitInit from 'canvaskit-wasm';
import {createGlassPainter} from 'liquidglass-skia-preview';
import {createCalmInteraction} from '../web/interaction.mjs';
import {createBackdropSampler} from './backdrop.mjs';
import {inAppMaterialUniforms, chromaOf, contrastSolid} from './material.mjs';
import {compileGlassEffects} from './renderer.mjs';

const kit = await CanvasKitInit();
const sources = Object.fromEntries(await Promise.all(['material','content','endpoint'].map(async name =>
  [name, await readFile(new URL(`shaders/${name}.sksl`, import.meta.url), 'utf8')])));

test('painter defaults draw the same lens and surface pixels without caller-loaded shaders', () => {
  const w=128,h=112,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  const pixels=new Uint8Array(w*h*4);
  for(let y=0;y<h;y++)for(let x=0;x<w;x++)pixels.set([x*2,y*2,(x+y)%256,255],(y*w+x)*4);
  const image=kit.MakeImage(info,pixels,w*4),surface=kit.MakeSurface(w,h),canvas=surface.getCanvas();
  const painters=[];
  try {
    painters.push(createGlassPainter(kit,sources));
    painters.push(createGlassPainter(kit));
    const results=painters.map(painter=>{
      painter.setSource(image);canvas.clear(kit.TRANSPARENT);
      painter.drawLens(canvas,{x:8,y:6,width:56,magnification:1.5});
      painter.drawSurface(canvas,{x:12,y:72,width:104,height:32,radius:12},{dark:true});
      surface.flush();return canvas.readPixels(0,0,info);
    });
    assert(results[0].some((v,i)=>i%4===3&&v>0),'comparison did not draw any glass');
    assert.deepEqual(results[1],results[0],'bundled defaults changed production pixels');
  } finally {painters.forEach(p=>p.dispose());surface.delete();image.delete();}
});

test('in-app surface parameters agree with the actual Kotlin factory across both appearances', async () => {
  const fixtures=JSON.parse(await readFile(new URL('fixtures/in-app-material.json',import.meta.url),'utf8'));
  const effects=compileGlassEffects(kit,sources);
  try {
    for(const {dark,tintAmount,values} of fixtures) {
      const actual=inAppMaterialUniforms(effects,{width:240,height:80,dark,tintAmount});
      for(const [key,value] of Object.entries(values)) {
        const expected=Array.isArray(value)?value:[value],got=Array.isArray(actual[key])?actual[key]:[actual[key]];
        expected.forEach((x,i)=>assert(Math.abs(x-got[i])<=1e-6,`${key}[${i}] dark${dark} tint${tintAmount}: ${got[i]} vs Kotlin${x}`));
      }
    }
  } finally {effects.dispose();}
});

test('clarity: 0 is regular glass, 1 is Tint 0, -1 is Tint 100, and it wins over the older name', () => {
  const effects=compileGlassEffects(kit,sources);
  try {
    for(const dark of [true,false]) {
      const at=options=>inAppMaterialUniforms(effects,{width:240,height:80,dark,...options});
      const regular=at({});
      for(const same of [{clarity:0},{clarity:NaN},{clarity:null},{clear:false},{tintAmount:50},{clarity:0,tintAmount:0,clear:true}])
        assert.deepEqual(at(same),regular,JSON.stringify(same));
      assert.deepEqual(at({clarity:1}),at({tintAmount:0}));assert.deepEqual(at({clear:true}),at({clarity:1}));
      assert.deepEqual(at({clarity:-1}),at({tintAmount:100}));assert.deepEqual(at({clarity:.5}),at({tintAmount:25}));
      assert.deepEqual(at({clarity:Infinity}),at({clarity:1}));assert.deepEqual(at({clarity:-7}),at({clarity:-1}));
      const steps=[-1,-.5,0,.5,1].map(clarity=>at({clarity}));
      steps.slice(1).forEach((m,i)=>assert(m.uFineShare>steps[i].uFineShare,'each step shows more of the page'));
      // Dark glass is as opaque at 0 as at 1, within 0.003, so only the tinted half is in order there.
      steps.slice(1,dark?3:5).forEach((m,i)=>assert(m.uTint[3]<steps[i].uTint[3],'and carries less tint'));
      for(const m of steps){assert.equal(m.uWideKernel,regular.uWideKernel);assert.equal(m.uLift,regular.uLift);}
    }
  } finally {effects.dispose();}
});

test('Increase Contrast turns glass into the solid the Compose library picks', async () => {
  const cases=JSON.parse(await readFile(new URL('fixtures/contrast-solid.json',import.meta.url),'utf8'));
  assert(cases.length>=30);
  // A step of the search toward black or white is 1/256 of the way, and Kotlin's runs in single precision.
  for(const {dark,amount,tint,lift,solid} of cases)
    contrastSolid(tint,lift,dark,amount).forEach((x,i)=>assert(Math.abs(x-solid[i])<=.005,`${tint} dark ${dark} at ${amount}, [${i}]: ${x} vs Kotlin ${solid[i]}`));
  const effects=compileGlassEffects(kit,sources);
  try {
    const at=increasedContrast=>inAppMaterialUniforms(effects,{width:240,height:80,dark:true,increasedContrast}).uContrastSolid;
    assert.deepEqual(at(0),[0,0,0,0]);
    assert.deepEqual(at(1),[.02,.02,.02,.95]);
  } finally {effects.dispose();}
});

test('the colour transfer uniforms are GlassMaterial.chromaOf: dark, light, Tint 0 and Tint 100 (#201, #208)', () => {
  const effects=compileGlassEffects(kit,sources);
  try {
    const near=(got,want,label)=>want.forEach((x,i)=>assert(Math.abs(x-got[i])<=1e-6,`${label}[${i}]: ${got[i]} vs ${x}`));
    const at=(dark,tintAmount)=>inAppMaterialUniforms(effects,{width:240,height:80,dark,tintAmount});
    // #208: Tint 0 carries |c| 0.336 / 0.334, so its weight is 1 and its transfer is the Tint 50 one (authored
    // extrapolation); Tint 100 has c = 0, so the transfer is off.
    const dark=at(true,50),light=at(false,50),zero=at(true,0),zeroLight=at(false,0),flat=at(true,100),flatLight=at(false,100);
    near(dark.uChromaGain,[1.317,1.256,1.314],'dark gain');
    near(dark.uChromaSlope,[-.427,-.351,-.429],'dark slope');
    near([dark.uChromaWeight],[1],'dark weight');
    near(light.uChromaGain,[.988,.952,.979],'light gain');
    near(light.uChromaSlope,[-.076,.028,-.045],'light slope');
    near([light.uChromaWeight],[1],'light weight');
    near(zero.uChromaGain,[1.317,1.256,1.314],'Tint 0 dark gain');near([zero.uChromaWeight],[1],'Tint 0 dark weight');
    near(zeroLight.uChromaGain,[.988,.952,.979],'Tint 0 light gain');near([zeroLight.uChromaWeight],[1],'Tint 0 light weight');
    for(const m of [flat,flatLight]) {
      near(m.uChromaGain,[0,0,0],'Tint 100 gain');near(m.uChromaSlope,[0,0,0],'Tint 100 slope');
      assert.equal(m.uChromaWeight,0);
    }
    assert.deepEqual(chromaOf(0),Array(7).fill(0));
    near(chromaOf(-.11),[1.317,1.256,1.314,-.427,-.351,-.429,.5],'half-weight dark');
  } finally {effects.dispose();}
});

test('a surface binds Compose GlassLight.Default unless given a light', () => {
  const effects=compileGlassEffects(kit,sources);
  try {
    assert.deepEqual(inAppMaterialUniforms(effects,{width:240,height:80}).uLight,[0,-1]);
    assert.deepEqual(inAppMaterialUniforms(effects,{width:240,height:80,light:[0,-1]}).uLight,[0,-1]);
    assert.throws(()=>inAppMaterialUniforms(effects,{width:240,height:80,light:[0]}),RangeError);
  } finally {effects.dispose();}
});

test('tint replaces the in-app tint as Compose Glass.tint does, keeping the dark lift', () => {
  const effects=compileGlassEffects(kit,sources);
  try {
    const base=inAppMaterialUniforms(effects,{width:240,height:80,dark:true});
    const tinted=inAppMaterialUniforms(effects,{width:240,height:80,dark:true,tint:[0.04,0.52,1,0.5]});
    assert.deepEqual(tinted.uTint,[10/255,133/255,1,128/255]);
    assert.equal(tinted.uLift,base.uLift);
    for(const key of Object.keys(base))if(key!=='uTint')assert.deepEqual(tinted[key],base[key],key);
    assert.deepEqual(inAppMaterialUniforms(effects,{width:240,height:80,dark:true,tint:null}),base);
    assert.throws(()=>inAppMaterialUniforms(effects,{width:240,height:80,tint:[1,1,1]}),RangeError);
    assert.throws(()=>inAppMaterialUniforms(effects,{width:240,height:80,tint:[1,1,1,2]}),RangeError);
  } finally {effects.dispose();}
});

test('wide-tone samples preserve global page coordinates outside a panels local origin', () => {
  const w=240,h=180,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  const pixels=new Uint8Array(w*h*4);
  for(let y=0;y<h;y++)for(let x=0;x<w;x++)pixels.set([x,y,64,255],(y*w+x)*4);
  const image=kit.MakeImage(info,pixels,w*4),surface=kit.MakeSurface(1,1),sampler=createBackdropSampler(kit);
  const probe=kit.RuntimeEffect.Make('uniform shader source;uniform float2 point;half4 main(float2 p){return source.eval(point);}');
  const paint=new kit.Paint(),canvas=surface.getCanvas();
  let allocated=0;
  const allocate=canvas.makeSurface.bind(canvas);
  canvas.makeSurface=info=>{allocated++;return allocate(info);};
  try {
    for(const [ox,oy] of [[80,80],[-10,-10],[100,30]]) {
      const host=surface.getCanvas();
      host.makeSurface=canvas.makeSurface;
      const sampled=sampler.shader(host,image,ox,oy,10);
      try {
        for(const [x,y] of [[100,40],[140,120]]) {
          const shader=probe.makeShaderWithChildren(new Float32Array([(x-ox)/4,sampled.strip+(y-oy)/4]),[sampled.shader]);
          try {
            paint.setShader(shader);canvas.drawPaint(paint);surface.flush();
            const p=canvas.readPixels(0,0,{...info,width:1,height:1});
            // Gaussian blur preserves a linear ramp away from source edges.
            assert(Math.abs(p[0]-x)<=2&&Math.abs(p[1]-y)<=2,`wide sample moved: origin${ox},${oy}, wanted${x},${y}, got${p[0]},${p[1]}`);
          } finally {paint.setShader(null);shader.delete();}
        }
      } finally {sampled.shader.delete();}
    }
    assert.equal(allocated,1,'moving panels reblurred an unchanged backdrop');
    sampler.reset();const rebuilt=sampler.shader(canvas,image,0,0,10);rebuilt.shader.delete();
    assert.equal(allocated,2,'reset reused stale tone data');
  } finally {paint.delete();probe.delete();sampler.dispose();surface.delete();image.delete();}
});

test('quarter-sized tone cache retains the requested Gaussian scale', () => {
  const w=256,h=96,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB},pixels=new Uint8Array(w*h*4);
  const frequency=2*Math.PI/64,amplitude=80,sigma=10;
  for(let y=0;y<h;y++)for(let x=0;x<w;x++) {
    const v=Math.round(128+amplitude*Math.cos(frequency*(x+.5)));
    pixels.set([v,v,v,255],(y*w+x)*4);
  }
  const image=kit.MakeImage(info,pixels,w*4),surface=kit.MakeSurface(1,1),canvas=surface.getCanvas();
  const sampler=createBackdropSampler(kit),backdrop=sampler.shader(canvas,image,0,0,sigma);
  const effect=kit.RuntimeEffect.Make('uniform shader source;uniform float2 point;half4 main(float2 p){return source.eval(point);}');
  const paint=new kit.Paint();let projection=0;
  try {
    for(let x=80;x<144;x++) {
      const shader=effect.makeShaderWithChildren(new Float32Array([(x+.5)/4,backdrop.strip+48/4]),[backdrop.shader]);
      try {
        paint.setShader(shader);canvas.drawPaint(paint);surface.flush();
        const p=canvas.readPixels(0,0,{...info,width:1,height:1});
        projection+=(p[0]-128)*Math.cos(frequency*(x+.5));
      } finally {paint.setShader(null);shader.delete();}
    }
    const gain=2*projection/(64*amplitude),expected=Math.exp(-.5*(frequency*sigma)**2);
    assert(Math.abs(gain-expected)<.04,`tone blur gain${gain} differs from independent Gaussian${expected}`);
    console.log(`WIDE_KERNEL gain=${gain.toFixed(4)} Gaussian=${expected.toFixed(4)}`);
  } finally {paint.delete();effect.delete();backdrop.shader.delete();sampler.dispose();surface.delete();image.delete();}
});

test('wide tone preserves opaque constant backdrops at every edge, including tiny and odd sizes', () => {
  const surface=kit.MakeSurface(1,1),canvas=surface.getCanvas(),sampler=createBackdropSampler(kit);
  const probe=kit.RuntimeEffect.Make('uniform shader source;uniform float2 point;half4 main(float2 p){return source.eval(point);}');
  const paint=new kit.Paint();
  const info={width:1,height:1,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  try {
    // Constant preservation is an independent property of a normalized, clamped Gaussian.
    // Small images and fractional quarter-resolution edges must not introduce transparent black.
    for(const [w,h] of [[1,1],[2,3],[17,19],[41,37],[241,181]]) {
      const pixels=new Uint8Array(w*h*4);
      for(let i=0;i<pixels.length;i+=4)pixels.set([64,128,192,255],i);
      const image=kit.MakeImage({...info,width:w,height:h},pixels,w*4);
      try {
        for(const sigma of [2.5,10,30]) {
          const sampled=sampler.shader(canvas,image,0,0,sigma);
          try {
            for(const [x,y] of [[.5,.5],[w-.5,.5],[.5,h-.5],[w-.5,h-.5],[w/2,h/2]]) {
              const shader=probe.makeShaderWithChildren(new Float32Array([x/4,sampled.strip+y/4]),[sampled.shader]);
              try {
                canvas.clear(kit.TRANSPARENT);paint.setShader(shader);canvas.drawPaint(paint);surface.flush();
                const p=canvas.readPixels(0,0,info);
                for(const [i,value] of [64,128,192,255].entries())
                  assert(Math.abs(p[i]-value)<=1,`opaque tone ${w}x${h}, sigma${sigma}, ${x},${y}: ${Array.from(p)}`);
              } finally {paint.setShader(null);shader.delete();}
            }
          } finally {sampled.shader.delete();}
        }
      } finally {sampler.reset();image.delete();}
    }
  } finally {paint.delete();probe.delete();sampler.dispose();surface.delete();}
});

test('in-app surfaces preserve measured plateaus, rounded coverage, source replacement and host transforms', async () => {
  const w=320,h=180,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  const surface=kit.MakeSurface(w,h),canvas=surface.getCanvas(),painter=createGlassPainter(kit,sources);
  const blackPixels=new Uint8Array(w*h*4);for(let i=3;i<blackPixels.length;i+=4)blackPixels[i]=255;
  const black=kit.MakeImage(info,blackPixels,w*4),white=kit.MakeImage(info,new Uint8Array(w*h*4).fill(255),w*4);
  const bounds={x:32,y:30,width:240,height:110,radius:[24,16,8,0]};
  const pixel=(pixels,x,y,c=0)=>pixels[(y*w+x)*4+c];
  try {
    assert.throws(()=>painter.drawSurface(canvas,bounds),/setSource/);
    // The Tint 50 plateaus of the lab fit (GlassMaterial.lab*, #200): dark 31.72 + 254.40 x - 101.01 x^2 over a flat
    // grey x (black 32, white 185), light 132.5 + 0.502 x (black 133, white clipped at 255). They were 35, 175, 136
    // and 247 under the earlier fit.
    for(const [source,dark,expected] of [[black,true,32],[white,true,185],[black,false,133],[white,false,255]]) {
      painter.setSource(source);canvas.clear(kit.TRANSPARENT);
      const matrix=Array.from(canvas.getTotalMatrix()),saves=canvas.getSaveCount();
      painter.drawSurface(canvas,bounds,{dark});surface.flush();
      const actual=canvas.readPixels(0,0,info);
      assert(Math.abs(pixel(actual,152,85)-expected)<=1,`in-app plateau ${dark}: ${pixel(actual,152,85)} != ${expected}`);
      assert.equal(pixel(actual,32,30,3),0,'top-left radius lost');
      assert.equal(pixel(actual,34,138,3),255,'bottom-left square corner lost');
      assert.equal(pixel(actual,0,0,3),0,'surface escaped its bounds');
      assert.deepEqual(Array.from(canvas.getTotalMatrix()),matrix);assert.equal(canvas.getSaveCount(),saves);
    }
    // With no material, positioned sampling must be exact even after a host transform.
    const ramp=new Uint8Array(w*h*4);
    for(let y=0;y<h;y++)for(let x=0;x<w;x++)ramp.set([x%256,y,64,255],(y*w+x)*4);
    const grid=kit.MakeImage(info,ramp,w*4);
    try {
      painter.setSource(grid);canvas.clear(kit.TRANSPARENT);canvas.save();canvas.translate(7,9);
      painter.drawSurface(canvas,bounds,{materialize:0});canvas.restore();surface.flush();
      const actual=canvas.readPixels(0,0,info);
      assert(Math.abs(pixel(actual,159,94)-152)<=1);assert(Math.abs(pixel(actual,159,94,1)-85)<=1);
      assert.throws(()=>painter.drawSurface(canvas,bounds,{tintAmount:NaN}),/material options/);
      assert.throws(()=>painter.drawSurface(canvas,{...bounds,radius:-1}),/Radius/);
      painter.setSource(black);
    } finally {grid.delete();}
    painter.dispose();painter.dispose();
    assert.equal(black.width(),w);assert.equal(white.width(),w);
    assert.throws(()=>painter.drawSurface(canvas,bounds),/disposed/);
  } finally {painter.dispose();surface.delete();black.delete();white.delete();}
});

test('public surface rendering is unchanged when a constant backdrop has only one pixel', () => {
  const w=160,h=96,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  const surface=kit.MakeSurface(w,h),canvas=surface.getCanvas(),painter=createGlassPainter(kit,sources);
  const backdrop=(width,height)=> {
    const pixels=new Uint8Array(width*height*4);
    for(let i=0;i<pixels.length;i+=4)pixels.set([64,128,192,255],i);
    return kit.MakeImage({...info,width,height},pixels,width*4);
  };
  const full=backdrop(w,h),tiny=backdrop(1,1),bounds={x:16,y:16,width:128,height:64,radius:20};
  try {
    for(const dark of [true,false]) {
      const results=[];
      for(const image of [full,tiny]) {
        painter.setSource(image);canvas.clear(kit.TRANSPARENT);
        painter.drawSurface(canvas,bounds,{dark});surface.flush();
        results.push(canvas.readPixels(0,0,info));
      }
      let worst=0;for(let i=0;i<results[0].length;i++)worst=Math.max(worst,Math.abs(results[0][i]-results[1][i]));
      assert(worst<=1,`constant backdrop changed public ${dark?'dark':'light'} material by ${worst} levels`);
    }
  } finally {painter.dispose();surface.delete();full.delete();tiny.delete();}
});

test('positioned lenses sample the page, preserve host transforms and borrow source ownership', async () => {
  const w=240,h=180,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  const pixels=new Uint8Array(w*h*4);
  for(let y=0;y<h;y++)for(let x=0;x<w;x++)pixels.set([x,y,64,255],(y*w+x)*4);
  const image=kit.MakeImage(info,pixels,w*4),surface=kit.MakeSurface(w,h);
  const painter=createGlassPainter(kit,sources),canvas=surface.getCanvas();
  try {
    assert.throws(()=>painter.drawLens(canvas,{x:20,y:30,width:80}),/setSource/);
    painter.setSource(image);
    const channel=(buffer,x,y,c=0)=>buffer[(y*w+x)*4+c];
    for(const [x,y,width,height] of [[10,15,80,80],[100,75,110,60],[-20,-10,80,80]]) {
      canvas.clear(kit.TRANSPARENT);
      // This test is about page mapping, so it uses the bare map (the default lens adds the preset's tint and rim).
      painter.drawLens(canvas,{x,y,width,height,magnification:1.25},{lighting:false});
      surface.flush();
      const actual=canvas.readPixels(0,0,info),cx=x+width/2,cy=y+height/2;
      assert.ok(Math.abs(channel(actual,cx,cy)-cx)<=1,'lens sampled the wrong horizontal page origin');
      assert.ok(Math.abs(channel(actual,cx,cy,1)-cy)<=1,'lens sampled the wrong vertical page origin');
      assert.equal(channel(actual,cx,cy,3),255);
      const gain=(channel(actual,cx+5,cy)-channel(actual,cx-5,cy))/10;
      assert.ok(gain>=.7&&gain<=.9,`centre magnification was lost: gain=${gain}`);
      assert.equal(channel(actual,w-1,0,3),0,'lens painted outside its coverage');
    }
    canvas.clear(kit.TRANSPARENT);canvas.save();canvas.translate(7,11);
    const before=Array.from(canvas.getTotalMatrix());
    painter.drawLens(canvas,{x:20,y:30,width:80});
    assert.deepEqual(Array.from(canvas.getTotalMatrix()),before,'painter leaked its canvas transform');
    canvas.restore();
    assert.throws(()=>painter.drawLens(canvas,{x:NaN,y:0,width:80}),/finite/);
    assert.throws(()=>painter.drawLens(canvas,{x:0,y:0,width:0}),/positive/);
    assert.throws(()=>painter.drawLens(canvas,{x:0,y:0,width:80,magnification:3}),/magnification/);
    assert.throws(()=>painter.setSource(null),/Image/);
    // Render a source+glass composition through the same public path a host uses.
    canvas.clear(kit.TRANSPARENT);canvas.drawImage(image,0,0);
    painter.drawLens(canvas,{x:22,y:24,width:108});
    painter.drawLens(canvas,{x:145,y:55,width:80,height:105,magnification:1.6});
    surface.flush();
    await mkdir('build',{recursive:true});
    const capture=surface.makeImageSnapshot();
    try {await writeFile('build/skia-painter.png',capture.encodeToBytes());} finally {capture.delete();}
    // Replacing a backdrop must not reuse stale pixels or take ownership of either image.
    const replacement=kit.MakeImage(info,new Uint8Array(w*h*4).fill(255),w*4);
    try {
      painter.setSource(replacement);
      canvas.clear(kit.TRANSPARENT);
      painter.drawLens(canvas,{x:20,y:30,width:80});surface.flush();
      assert.equal(channel(canvas.readPixels(0,0,info),60,70),255,'backdrop replacement was ignored');
      painter.setSource(image);
      assert.equal(replacement.width(),w);
    } finally {replacement.delete();}
    painter.dispose();painter.dispose();
    assert.equal(image.width(),w,'painter deleted its borrowed image');
    assert.throws(()=>painter.setSource(image),/disposed/);
    assert.throws(()=>painter.drawLens(canvas,{x:0,y:0,width:80}),/disposed/);
  } finally {painter.dispose();surface.delete();image.delete();}
});

test('portable Calm renders bounded material bias and exact release recovery', () => {
  const w=400,h=220,info={width:w,height:h,colorType:kit.ColorType.RGBA_8888,
    alphaType:kit.AlphaType.Premul,colorSpace:kit.ColorSpace.SRGB};
  const image=kit.MakeImage(info,new Uint8Array(w*h*4).fill(255),w*4),surface=kit.MakeSurface(w,h);
  const painter=createGlassPainter(kit,sources),canvas=surface.getCanvas();painter.setSource(image);
  try {
    for(const bounds of [{x:172,y:82,width:56,height:56},{x:40,y:74,width:320,height:72},
      {x:40,y:74,width:320,height:62,pressScale:1.05,pressGrowth:0,pullShape:'area-preserving'}]) {
      const motion=createCalmInteraction({...bounds,viewportWidth:w,viewportHeight:h});
      const cx=bounds.x+bounds.width/2,cy=bounds.y+bounds.height/2;
      function render(state) {
        canvas.clear(kit.TRANSPARENT);canvas.save();
        try {
          const [a,b,c,d]=state.matrix;
          canvas.translate(cx+state.offset[0],cy+state.offset[1]);
          canvas.concat([a,b,0,c,d,0,0,0,1]);canvas.translate(-cx,-cy);
          painter.drawLens(canvas,bounds);
        } finally {canvas.restore();}
        surface.flush();return canvas.readPixels(0,0,info);
      }
      const rest=render(motion.sample(0));motion.press(0,1e6,1e6);
      const state=motion.sample(2),held=render(state);
      assert.notDeepEqual(held,rest,'feedback never reached the renderer');
      let left=w,right=-1,top=h,bottom=-1;
      for(let y=0;y<h;y++)for(let x=0;x<w;x++)if(held[(y*w+x)*4+3]>=128) {
        left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);
      }
      assert.ok(Math.abs((left+right+1)/2-cx-state.offset[0])<=.5,'horizontal drawing bias was not applied');
      assert.ok(Math.abs((top+bottom+1)/2-cy-state.offset[1])<=.5,'vertical drawing bias was not applied');
      if(bounds.pullShape==='area-preserving') {
        assert.ok(Math.hypot(...state.offset)<=3.5,'navigation exceeded the selected displacement bound');
        // A wide bar takes only the diagonal's vertical part (Compose GlassPull, iOS 27's held Phone bar keeps its
        // edges through a sideways drag): taller and narrower about its 1.05 press, drawn as sampled, no x bias.
        assert.ok(state.matrix[0]<1.05&&state.matrix[3]>1.05,'a diagonal pull did not act as its vertical part');
        assert.ok(Math.abs(right-left+1-320*state.matrix[0])<=1,'diagonal navigation width was not drawn as sampled');
        assert.ok(Math.abs(bottom-top+1-62*state.matrix[3])<=1,'diagonal navigation height was not drawn as sampled');
        assert.equal(state.offset[0],0,'a wide bar moved sideways with the pull');
        // The resistance is taken on that vertical part too: the same pull straight up lands on the same shape.
        const upright=createCalmInteraction({...bounds,viewportWidth:w,viewportHeight:h});
        upright.press(0,0,1e6);const alone=upright.sample(2);
        for(let i=0;i<4;i++)assert.ok(Math.abs(state.matrix[i]-alone.matrix[i])<1e-9,'a sideways drag changed the vertical pull');
        assert.ok(Math.abs(state.offset[1]-alone.offset[1])<1e-9,'a sideways drag changed the vertical bias');
      } else if(bounds.width===320) {
        assert.ok(right-left+1<=326,'large card exceeded press + pull width envelope');
        assert.ok(bottom-top+1<=76,'large card exceeded press + pull height envelope');
      }
      motion.release(2);assert.deepEqual(render(motion.sample(5)),rest,'release did not restore the exact image');
    }
  } finally {painter.dispose();surface.delete();image.delete();}
});
