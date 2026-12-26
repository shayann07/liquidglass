import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createCalmInteraction} from './interaction.mjs';
import {calmFeedback} from './core.mjs';

const near = (a,b,tolerance=1e-8) => assert.ok(Math.abs(a-b)<=tolerance, `${a} differs from ${b}`);
const options = {width:320,height:72,radius:36,x:20,y:20,viewportWidth:360,viewportHeight:112};

test('whole-bar extreme pulls stay below the original Phone T04 body-height bound', () => {
  // IMG_6756 at PTS 20819/600 and 29863/600: unoccluded bar186 -> 204..205px.
  // This is a ceiling, not a fitted trajectory: the reference contains no finger coordinates.
  const density=3, width=834/density, height=186/density, radius=93/density;
  let maximum=0;
  for(const press of [{}, {pressScale:1.05,pressGrowth:0,pullShape:'area-preserving'}]) for(let degrees=0;degrees<360;degrees+=5) {
    const angle=degrees*Math.PI/180, motion=createCalmInteraction({width,height,radius,...press});
    motion.press(0,Math.cos(angle)*10000,Math.sin(angle)*10000);
    for(let frame=1;frame<=240;frame++) {
      const time=frame/120;
      if(frame===120)motion.release(time);
      const [, , c,d]=motion.sample(time).matrix;
      // Independent support function of a transformed capsule; no renderer's bounds helper.
      const bodyHeight=2*(Math.abs(c)*(width/2-radius)+radius*Math.hypot(c,d))*density;
      maximum=Math.max(maximum,bodyHeight);
      assert.ok(bodyHeight<=205,`bar exceeded the original extreme bound: ${bodyHeight}`);
    }
  }
  assert.ok(maximum>186,'test never exercised material growth');
  console.log(`PHONE_T04_BAR maximum=${maximum.toFixed(4)} reference=204..205`);
});

test('navigation stretch matches paired Phone dimensions without adding area or moving its layout', () => {
  const options={width:278,height:62,pressScale:1.05,pressGrowth:0,pullShape:'area-preserving'};
  for (const direction of [-1,1]) {
    const motion=createCalmInteraction(options);
    motion.press(0,0,direction*10000);
    const held=motion.sample(2), [a,b,c,d]=held.matrix;
    near(3*options.width*a,834,4);near(3*options.height*d,205,1.1);
    near(a*d-b*c,1.05**2,1e-8);
    near(b,0);near(c,0);
    near(held.offset[0],0);near(held.offset[1]*3,direction*10.416,1e-6);
    if(direction<0) {
      const centre=283.5+held.offset[1]*3,halfHeight=3*options.height*d/2;
      near(centre-halfHeight,171.5,1);near(centre+halfHeight,375,1);
    }
    console.log(`PHONE_T04_DIMENSIONS width=${3*options.width*a} height=${3*options.height*d}`);
    const release=motion.release(2);assert.deepEqual(release.matrix,held.matrix);
    assert.deepEqual(release.offset,held.offset);
    assert.deepEqual(motion.sample(5).matrix,[1,0,0,1]);
    assert.deepEqual(motion.sample(5).offset,[0,0]);
  }
  const normal=createCalmInteraction(options);normal.press(0,0,20);
  const moderate=normal.sample(2).matrix[3]*186;
  assert(moderate>195.3&&moderate<199,'ordinary drag reached its extreme too early');
  const reduced=createCalmInteraction({...options,reducedMotion:true});
  reduced.press(0,10000,10000);assert.deepEqual(reduced.sample(2).matrix,[1,0,0,1]);
  assert.deepEqual(reduced.sample(2).offset,[0,0]);
  assert.throws(()=>createCalmInteraction({...options,pullShape:'unknown'}),/Pull shape/);
});

test("the tab bar's pull follow (.06) draws a held bar up slowly", () => {
  // GlassTabBar.kt: at .06 a 360 px pull on the 834 x 186 px pressed bar raises its top and bottom edges by 3.3 and 1.2 px
  // and takes 9 px off its width.
  const bar={width:278,height:62,pressScale:1.05,pressGrowth:0,pullShape:'area-preserving'};
  const pulled=follow=>{
    const motion=createCalmInteraction({...bar,...follow});motion.press(0,0,-120);
    const {matrix:[a,,,d],offset:[,oy]}=motion.sample(3),grow=(d-1.05)*186/2;
    return [grow-3*oy,-3*oy-grow,(1.05-a)*834];
  };
  const [top,bottom,width]=pulled({pullFollow:.06});
  near(top,3.3,.1);near(bottom,1.2,.1);near(width,9,.5);
  // GlassPull.kt's law for the same pull: the share of the limit reached, then .047 of log strain and .056 of the height.
  for(const [options,follow] of [[{pullFollow:.06},.06],[{},.2]]) {
    const share=Math.tanh(360*follow/(1.05*186/2)),grow=1.05*186*(Math.exp(.047*share)-1)/2,rise=.056*186*share;
    const seen=pulled(options);
    near(seen[0],rise+grow,1e-6);near(seen[1],rise-grow,1e-6);near(seen[2],1.05*834*(1-Math.exp(-.047*share)),1e-6);
  }
  for(const bad of [0,-1,NaN])assert.throws(()=>createCalmInteraction({...bar,pullFollow:bad}),/Pull follow/);
  assert.throws(()=>createCalmInteraction({width:278,height:62,pullFollow:.06}),/Pull follow/);
});

test('navigation press matches ordinary hold and stays gradual at viewport edges', () => {
  const motion=createCalmInteraction({width:278,height:62,pressScale:1.05,pressGrowth:0});
  motion.press(0);
  const early=motion.sample(.04),held=motion.sample(2);
  assert(early.press>0&&early.press<.2);
  near(held.matrix[0],1.05);near(held.matrix[3]*186,196,1);
  // A tight viewport changes the equilibrium, not the pace at which it is reached.
  const edge=createCalmInteraction({width:200,height:60,x:1,y:20,viewportWidth:202,viewportHeight:100,
    pressScale:1.05,pressGrowth:0});
  edge.press(0);const growing=edge.sample(.1);
  near(growing.matrix[0],1+.01*growing.press);
  assert(growing.matrix[0]<1.01);
  const partial=createCalmInteraction({width:200,height:60,x:1,y:-20,viewportWidth:202,viewportHeight:100,
    pressScale:1.05,pressGrowth:0});
  partial.press(0);const clipped=partial.sample(2);
  near(clipped.matrix[0],1.01);near(clipped.matrix[3],1.05);
  for(const bad of [{pressScale:NaN},{pressScale:.5},{pressScale:3},{pressGrowth:-1}])
    assert.throws(()=>createCalmInteraction({...options,...bad}),/Press scale/);
});

test('press is gradual, does not snap on release, and eventually stops requesting frames', () => {
  const motion=createCalmInteraction(options);
  assert.deepEqual(motion.press(0).matrix,[1,0,0,1]);
  const early=motion.sample(.04), later=motion.sample(.12), held=motion.sample(2);
  assert(early.press>0&&early.press<.2);assert(later.press>early.press&&later.press<.6);
  near(held.matrix[0],1.0125);near(held.matrix[3],1.03);assert.equal(held.active,false);
  const release=motion.release(2);assert.deepEqual(release.matrix,held.matrix);assert(release.active);
  const fading=motion.sample(2.1);assert(fading.press>0&&fading.press<held.press);
  assert.deepEqual(motion.sample(5),{matrix:[1,0,0,1],offset:[0,0],press:0,held:false,active:false});
});

test('independent frame cadence never advances a new input target into its past', () => {
  function run(hz) {
    const motion=createCalmInteraction(options), events=[];
    for(let i=0;i<=120;i++)events.push({time:i/120,type:'input'});
    for(let i=0;i<=hz;i++)events.push({time:i/hz,type:'frame'});
    events.sort((a,b)=>a.time-b.time||a.type.localeCompare(b.type));
    for(const {time,type} of events) {
      if(type==='input')motion.press(time,600*Math.sin(time*4),200*Math.cos(time*3));
      else motion.sample(time);
    }
    motion.release(1);return motion.sample(1.08);
  }
  const reference=run(120);
  for(const hz of [30,60,90,144]) {
    const actual=run(hz);actual.matrix.forEach((n,i)=>near(n,reference.matrix[i]));
    near(actual.press,reference.press);
  }
  const motion=createCalmInteraction(options);motion.press(0);motion.press(.1,300,0);
  const current=motion.sample(.11);assert.deepEqual(motion.sample(.09),current);
  assert.throws(()=>motion.press(.09),/monotonic/);
});

test('huge over-pulls have the same recovery as saturated pulls, with no hidden displacement', () => {
  const normal=createCalmInteraction(options),extreme=createCalmInteraction(options);
  normal.press(0,1e6,-1e6);extreme.press(0,Number.MAX_VALUE,-Number.MAX_VALUE);
  for(const time of [.05,.15,1,10]) {
    const a=normal.sample(time),b=extreme.sample(time);a.matrix.forEach((v,i)=>near(v,b.matrix[i]));
  }
  normal.release(10);extreme.release(10);
  for(const time of [10.1,10.2,11,20]) {
    const a=normal.sample(time),b=extreme.sample(time);a.matrix.forEach((v,i)=>near(v,b.matrix[i]));
  }
  assert.equal(extreme.sample(20).active,false);
});

test('idle hold resumes, re-grab retains continuity, and reduced motion or resize cancels stale gestures', () => {
  const motion=createCalmInteraction(options);motion.press(0);const held=motion.sample(20);
  motion.press(20,200,0);assert.notDeepEqual(motion.sample(20.1).matrix,held.matrix);
  const before=motion.release(20.1);assert.deepEqual(motion.press(20.1,-20,0).matrix,before.matrix);
  const reduced=motion.setReducedMotion(true,20.2);assert.deepEqual(reduced.matrix,[1,0,0,1]);
  assert.equal(motion.press(20.3,1e9,1e9).active,false);assert.deepEqual(motion.sample(21).matrix,[1,0,0,1]);
  motion.setReducedMotion(false,22);motion.press(22,200,0);motion.sample(22.2);
  const resized=motion.resize({width:240},22.2);assert.deepEqual(resized.matrix,[1,0,0,1]);assert(!resized.held);
  motion.press(22.3);assert(motion.sample(22.4).press>0);
  assert(motion.sample(1e308).matrix.every(Number.isFinite));
});

test('all screen edges and diagonal extremes contain the full biased material outline', () => {
  for(const pullShape of ['adaptive','area-preserving']) for(const [w,h,r] of [[56,56,28],[320,72,36],[320,180,20]]) {
    for(const [x,y] of [[0,0],[400-w,0],[0,300-h],[400-w,300-h],[40,20]]) {
      if(x+w>400||y+h>300)continue;
      for(const [dx,dy] of [[1e6,0],[-1e6,0],[0,1e6],[0,-1e6],[1e6,1e6],[-1e6,-1e6]]) {
        const motion=createCalmInteraction({width:w,height:h,radius:r,x,y,viewportWidth:400,viewportHeight:300,pullShape});
        motion.press(0,dx,dy);
        for(const time of [.03,.1,.3,1]) {
          const state=motion.sample(time),[a,b,c,d]=state.matrix,[ox,oy]=state.offset,cx=x+w/2,cy=y+h/2;
          if(pullShape==='adaptive')assert.deepEqual(state.offset,[0,0]);
          // Sample the actual rounded outline; independent of the controller's support-width solver.
          for(let k=0;k<64;k++) {
            const angle=k*Math.PI/32,cos=Math.cos(angle),sin=Math.sin(angle);
            const px=Math.sign(cos)*(w/2-r)+r*cos,py=Math.sign(sin)*(h/2-r)+r*sin;
            const tx=cx+ox+a*px+b*py,ty=cy+oy+c*px+d*py;
            assert(tx>=-1e-8&&tx<=400+1e-8&&ty>=-1e-8&&ty<=300+1e-8,`outline escaped: ${tx},${ty}`);
          }
          if(w>=2*h) {near(b,0);near(c,0);}
        }
      }
    }
  }
});

test('settled geometry preserves the existing portable contract for controls, pills and cards', () => {
  for(const [w,h,r] of [[56,56,28],[320,72,36],[320,180,20]]) {
    for(const [dx,dy] of [[0,0],[15,30],[-1e6,0],[1e6,-1e6]]) {
      const expected=calmFeedback(w,h,dx,dy,true,r), c=Math.cos(expected.angle),s=Math.sin(expected.angle);
      const motion=createCalmInteraction({width:w,height:h,radius:r});motion.press(0,dx,dy);
      const [a,b,e,d]=motion.sample(20).matrix;
      near(a,(expected.along*c*c+expected.across*s*s)*expected.pressX);
      near(d,(expected.along*s*s+expected.across*c*c)*expected.pressY);
      near(b,(expected.along-expected.across)*c*s*expected.pressY);
      near(e,(expected.along-expected.across)*c*s*expected.pressX);
    }
  }
  assert.throws(()=>createCalmInteraction({...options,width:0}),/dimensions/);
  assert.throws(()=>createCalmInteraction({...options,viewportHeight:undefined}),/viewport/);
  const motion=createCalmInteraction(options);
  assert.throws(()=>motion.press(0,NaN),/displacement/);assert.throws(()=>motion.sample(-1),/timestamps/);
});

import {createFreeButton} from './interaction.mjs';

test('free-button release remains continuous across diagonal anchor directions', () => {
  const trace = degrees => {
    const button = createFreeButton({size:186,density:3});
    const angle = degrees * Math.PI / 180;
    button.down(0); button.move(.5, 300*Math.cos(angle), 300*Math.sin(angle)); button.up(1);
    return Array.from({length:121}, (_,i) => {
      const d = button.sample(1+i/120), a = d.angle*Math.PI/180;
      return [186*d.pressScale*Math.hypot(d.along*Math.cos(a),d.across*Math.sin(a)),d.tx,d.ty];
    });
  };
  for (const diagonal of [-135,-45,45,135]) {
    const before = trace(diagonal-.01), after = trace(diagonal+.01);
    for (let i=0;i<before.length;i++) for (let axis=0;axis<3;axis++)
      near(before[i][axis],after[i][axis],.1);
  }
});

test('free-button width is continuous across diagonal pull directions', () => {
  const width = degrees => {
    const button = createFreeButton({size:186,density:3});
    const r = degrees * Math.PI / 180;
    button.down(0);
    button.move(.5, 300 * Math.cos(r), 300 * Math.sin(r));
    const d = button.sample(1), angle = d.angle * Math.PI / 180;
    return 186 * d.pressScale * Math.hypot(d.along * Math.cos(angle), d.across * Math.sin(angle));
  };
  for (const diagonal of [-135,-45,45,135])
    near(width(diagonal - .01), width(diagonal + .01), .1);
});
import {readFileSync} from 'node:fs';

test('free button: every frame of the Kotlin-exported trajectories is reproduced', () => {
  const fixture = JSON.parse(readFileSync(new URL('../skia/fixtures/free-button.json', import.meta.url), 'utf8'));
  const b = fixture.button;
  let worstPx = 0, worstScalar = 0;
  for (const s of fixture.scenarios) {
    const button = createFreeButton({size: b.size, density: b.density, pressScale: b.pressScale,
      pressGrowth: b.pressGrowth, pressLift: b.pressLift, pullFollow: b.pullFollow, pullElongation: b.pullElongation,
      pullWidthRatio: b.pullWidthRatio, pullLimit: b.pullLimit, pullLiftShare: b.pullLiftShare,
      pullReleaseDampingX: b.pullReleaseDampingX ?? .3, uprightPull: b.uprightPull ?? true});
    let next = 0;
    for (const [t, glow, pressScale, along, across, angle, tx, ty, pullX] of s.frames) {
      while (next < s.calls.length && s.calls[next][0] <= t + 1e-9) {
        const [ct, op, x, y] = s.calls[next++];
        if (op === 'down') button.down(ct); else if (op === 'up') button.up(ct); else button.move(ct, x, y);
      }
      const o = button.sample(t);
      for (const [a, e] of [[o.tx, tx], [o.ty, ty], [o.pullX, pullX]]) worstPx = Math.max(worstPx, Math.abs(a - e));
      for (const [a, e] of [[o.glow, glow], [o.pressScale, pressScale], [o.along, along], [o.across, across]])
        worstScalar = Math.max(worstScalar, Math.abs(a - e));
      const matrix = (u,v,degrees) => {
        const c=Math.cos(degrees*Math.PI/180),s=Math.sin(degrees*Math.PI/180);
        return [u*c*c+v*s*s,(u-v)*c*s,u*s*s+v*c*c];
      };
      const actual=matrix(o.along,o.across,o.angle),expected=matrix(along,across,angle);
      for(let i=0;i<3;i++) worstScalar=Math.max(worstScalar,Math.abs(actual[i]-expected[i]));
    }
  }
  assert.ok(worstPx < .1, `offset or pull differs by ${worstPx} px`);
  // Compose ends a spring once it is within its 0.01 visibility threshold; a scale can sit 0.003 off then.
  assert.ok(worstScalar < 3e-3, `a scalar differs by ${worstScalar}`);
  console.log(`FREE_BUTTON worst ${worstPx.toFixed(4)} px, ${worstScalar.toExponential(2)}`);
});

test('free button: the size blend and the scroll cancel reproduce every frame of the Kotlin-exported trajectories', () => {
  const fixture = JSON.parse(readFileSync(new URL('../skia/fixtures/free-button-sizes.json', import.meta.url), 'utf8'));
  const b = fixture.button;
  const f = Object.fromEntries(fixture.frameFields.map((name, i) => [name, i]));
  let worstPx = 0, worstScalar = 0;
  for (const s of fixture.scenarios) {
    const c = s.control;
    const button = createFreeButton({size: Math.max(c.width, c.height), width: c.width, height: c.height, radius: c.radius,
      density: b.density, pressScale: b.pressScale, pressGrowth: b.pressGrowth, pressLift: b.pressLift,
      pullFollow: b.pullFollow, pullElongation: b.pullElongation, pullWidthRatio: b.pullWidthRatio,
      pullLimit: b.pullLimit, pullLiftShare: b.pullLiftShare, pullReleaseDampingX: b.pullReleaseDampingX});
    let next = 0;
    for (const row of s.frames) {
      const t = row[f.t];
      while (next < s.calls.length && s.calls[next][0] <= t + 1e-9) {
        const [ct, op, x, y] = s.calls[next++];
        if (op === 'down') button.down(ct); else if (op === 'up') button.up(ct);
        else if (op === 'cancel') button.cancel(ct); else button.move(ct, x, y);
      }
      const o = button.sample(t);
      for (const [a, e] of [[o.tx, row[f.tx]], [o.ty, row[f.ty]], [o.pullX, row[f.pullX]]]) worstPx = Math.max(worstPx, Math.abs(a - e));
      for (const [a, e] of [[o.glow, row[f.glow]], [o.pressScale, row[f.pressScale]], [o.pressScaleY, row[f.pressScaleY]],
        [o.along, row[f.along]], [o.across, row[f.across]]]) worstScalar = Math.max(worstScalar, Math.abs(a - e));
    }
  }
  assert.ok(worstPx < .1, `offset or pull differs by ${worstPx} px`);
  assert.ok(worstScalar < 3e-3, `a scalar differs by ${worstScalar}`);
  console.log(`FREE_BUTTON_SIZES worst ${worstPx.toFixed(4)} px, ${worstScalar.toExponential(2)}`);
});

test('free button: a control of 160 dp and more never leaves its place and a cancel does not ring', () => {
  const card = createFreeButton({size: 600, width: 600, height: 450, radius: 72, density: 3});
  card.down(0); card.move(.5, 0, -600);
  for (let t = .5; t < 1.5; t += 1 / 60) near(card.sample(t).ty, 0, 1e-6);
  const pill = createFreeButton({size: 150, density: 3});
  pill.down(0); pill.move(.3, 0, -300); pill.cancel(.6);
  let previous = Infinity;
  for (let t = .6; t < 1.6; t += 1 / 120) {
    const o = pill.sample(t);
    assert.ok(o.ty <= 1e-6, 'no overshoot past rest');
    assert.ok(Math.abs(o.ty) <= previous + 1e-6, 'monotonic return');
    previous = Math.abs(o.ty);
  }
});
