/** Apache-2.0. Experimental adapter for the production SkSL shaders, using CanvasKit 0.42. */
export function compileGlassEffects(kit, sources) {
  const effects = {}, bindings = {};
  let disposed = false;
  try {
    for (const name of ['material', 'content', 'endpoint']) {
      const source = sources[name];
      if (typeof source !== 'string') throw new TypeError(`Missing ${name} SkSL source`);
      let diagnostic = '';
      const effect = kit.RuntimeEffect.Make(source, message => { diagnostic = message; });
      if (!effect) throw new Error(`${name}: ${diagnostic}`);
      effects[name] = effect;
      // Reflection crosses the JS/Wasm boundary. The compiled ABI is immutable: inspect it
      // once, not hundreds of times per frame when a host draws several glass surfaces.
      const layout = Array.from({length: effect.getUniformCount()}, (_, i) => ({
        name: effect.getUniformName(i), ...effect.getUniform(i),
      }));
      bindings[name] = {
        layout, keys: new Set(layout.map(u => u.name)), count: effect.getUniformFloatCount(),
        children: [...source.matchAll(/uniform\s+shader\s+(\w+)\s*;/g)].map(m => m[1]),
      };
    }
  } catch (error) { Object.values(effects).forEach(e => e.delete()); throw error; }

  return {
    /** Every declared uniform and child must be supplied. Returned shader belongs to caller. */
    shader(name, values, inputs) {
      if (disposed) throw new Error('Glass effects disposed');
      const effect = effects[name];
      if (!effect) throw new RangeError(`Unknown pass: ${name}`);
      const binding = bindings[name], uniforms = new Float32Array(binding.count);
      for (const descriptor of binding.layout) {
        const key = descriptor.name;
        const value = values[key];
        const components = typeof value === 'number' ? [value] : value;
        const length = descriptor.rows * descriptor.columns;
        if (!components || components.length !== length || !Array.from(components).every(Number.isFinite))
          throw new TypeError(`${key} requires ${length} finite components`);
        uniforms.set(components, descriptor.slot);
      }
      for (const key of Object.keys(values)) if (!binding.keys.has(key)) throw new TypeError(`Unknown uniform: ${key}`);
      const bound = binding.children.map(key => {
        if (!inputs?.[key]) throw new TypeError(`Missing shader child: ${key}`);
        return inputs[key];
      });
      for (const key of Object.keys(inputs)) if (!binding.children.includes(key)) throw new TypeError(`Unknown child: ${key}`);
      return effect.makeShaderWithChildren(uniforms, bound);
    },
    /** Describe the exact ABI for a host binding; no hardcoded byte offsets. */
    layout(name) {
      if (disposed) throw new Error('Glass effects disposed');
      const effect = effects[name];
      if (!effect) throw new RangeError(`Unknown pass: ${name}`);
      // Public inspection cannot mutate the descriptors used by later draws.
      return bindings[name].layout.map(u => ({...u}));
    },
    dispose() {
      if (!disposed) { disposed = true; Object.values(effects).forEach(e => e.delete()); }
    },
  };
}

/** A whole set of `material` uniforms to start from: the lens `drawLens` draws. */
export {clearLensUniforms} from './material.mjs';
