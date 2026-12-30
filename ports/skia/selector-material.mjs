// Apache-2.0. The Compose Calm selector's material, as shader uniforms: the production pill,
// lens and bar styles (exported by GlassSelectorPortMaterialTest) blended by the same rules as
// glassSelectorMaterial / glassSelectorFormation in GlassTabBar.kt.
import {CALM_SELECTOR_MATERIAL_DATA as DATA} from './selector-material-data.mjs';
import {chromaOf, controlInterior, tintAmountOf} from './material.mjs';

/** Decisions, not quantities: they snap at the midpoint (lerpGlassStyle). */
const SNAP = new Set(['uProfile', 'uRestMap']);
/** Lengths that may be unset (-1): an unset end snaps at the midpoint (GlassMorph `d`). */
const OPTIONAL_DP = new Set(['contactShadowBlur', 'contactShadowOffset']);
/** Host terms, not shader uniforms. */
const HOST = new Set(['inkFoldCorners', 'rawShare', 'rawBlur', 'bodyBandScale', 'contactShadow', 'contactShadowInside', 'contactShadowBlur', 'contactShadowOffset']);
/** GlassMaterial.usesDetailCross: 0 < reach <= labDetailReach (1/3 dp as a float) * 1.001, a slack for Dp lerp rounding. */
const DETAIL_REACH = Math.fround(1 / 3) * Math.fround(1.001);
const clamp = (x, lo, hi) => Math.min(Math.max(x, lo), hi);
const smoothstep = (e0, e1, x) => { const u = clamp((x - e0) / (e1 - e0), 0, 1); return u * u * (3 - 2 * u); };
// Compose's sRGB Color stores 8 bits per channel.
const q8 = x => Math.floor(clamp(x, 0, 1) * 255 + .5) / 255;

function lerpTint(a, b, t) {
  if (t <= 0) return a.slice();
  if (t >= 1) return b.slice();
  const alpha = a[3] + (b[3] - a[3]) * t;
  if (alpha <= 1e-5) return [b[0], b[1], b[2], q8(alpha)];
  const ch = (x, y) => clamp((x * a[3] + (y * b[3] - x * a[3]) * t) / alpha, 0, 1);
  return [q8(ch(a[0], b[0])), q8(ch(a[1], b[1])), q8(ch(a[2], b[2])), q8(alpha)];
}

// How far a held lens is the dark tab bar's (Compose's darkLensShare): its outline tone over its formation is .36 there
// and .97 and more on the light one; 0 without that bar's wide band.
function darkLensShare({uHeldEdgeTone: tone, uHeldLens: held, bodyBandScale = 1}) {
  return tone < .001 || held < .0001 || bodyBandScale <= 1 ? 0 : 1 - smoothstep(.55, .85, tone / held);
}

function lerpStyle(style, t) {
  t = clamp(t, 0, 1);
  const a = style.pill, b = style.lens, out = {};
  // The outline outside the glass: only the styles that draw one carry it (light Calm's lens, #104).
  if (a.uOuterContour || b.uOuterContour) {
    const [from, to] = [a, b].map(s => s.uOuterContour ?? [0, 0]);
    out.uOuterContour = from.map((x, i) => t <= 0 ? x : t >= 1 ? to[i] : x + (to[i] - x) * t);
  }
  for (const key of Object.keys(a)) {
    if (key === 'uOuterContour') continue;
    if (key === 'uTint') out.uTint = lerpTint(a.uTint, b.uTint, t);
    else if (key === 'uHeldInk') out.uHeldInk = (t < .5 ? a : b).uHeldInk > .5 ? 1 : 0; // the seamed map's share: heldInk
    else if (SNAP.has(key) || (OPTIONAL_DP.has(key) && (a[key] < 0 || b[key] < 0))) out[key] = t < .5 ? a[key] : b[key];
    else if (key.startsWith('uChroma')) continue; // derived below from the blended detail lift
    else out[key] = t <= 0 ? a[key] : t >= 1 ? b[key] : a[key] + (b[key] - a[key]) * t;
  }
  // The four-tap detail kernel is chosen from the blended reach in dp, never blended itself (LiquidGlass.kt).
  if ('uDetailCross' in a) out.uDetailCross = out.uBlur > 0 && out.uBlur <= DETAIL_REACH ? 1 : 0;
  // The colour transfer is derived from the blended detail lift, as LiquidGlass.kt does (GlassMaterial.chromaOf).
  if ('uChromaGain' in a) {
    const chroma = chromaOf(out.uDetailLift);
    Object.assign(out, {uChromaGain: chroma.slice(0, 3), uChromaSlope: chroma.slice(3, 6), uChromaWeight: chroma[6]});
  }
  // An ink split that follows dispersion snaps with the identity (GlassMorph `s`).
  const follows = t < .5 ? style.pillInkFollows : style.lensInkFollows;
  if (style.pillInkFollows || style.lensInkFollows) out.uInkSplit = follows ? out.uAberration : (t < .5 ? a : b).uInkSplit;
  return out;
}

// glassTransitStyle's pigment fade: the product clamped to .95, with a fuller recovery tail below .45 (#111; authored)
// that leaves everything from .45 up unchanged.
function transitPigmentFade(product) {
  const raw = clamp(product, 0, .95);
  if (raw === 0 || raw >= .45) return raw;
  const u = raw / .45;
  return clamp(raw + .45 * (Math.pow(u, .38) - u) * (1 - u), 0, .95);
}

/**
 * The selector's material for a formation, tap transit appearance and held travel, as
 * GlassTabBar draws it: `values` (shader uniforms, lengths in dp; `rawShare` is the host's
 * share of raw backdrop over the bar it looks through) and `uFormation` (the band's fold or
 * rim-mirror blend).
 */
export function calmSelectorMaterial({dark = true, formation = 0, transit = 0, heldTravel = 0, formedTap = false,
  formedHold = false, holdReleasing = false, flickLanding = false, holdLook = formation, holdRim = formation, holdFringe = 0} = {}) {
  if (![formation, transit, heldTravel, holdLook, holdRim, holdFringe].every(Number.isFinite)) throw new RangeError('Finite formation, transit, heldTravel, holdLook, holdRim and holdFringe required');
  const style = DATA.styles[dark ? 'dark' : 'light'];
  // Pigment: the lens/pill blend, its tint faded by the transit (glassTransitStyle).
  // holdLook lets a released hold's fill drain slower than its formation (#103).
  const pigment = lerpStyle(style, Math.max(formation, holdLook));
  const raw = clamp(transit * style.tapTintFade, 0, .95);
  const amount = raw > 0 && raw < .45
    ? clamp(raw + .45 * (Math.pow(raw / .45, .38) - raw / .45) * (1 - raw / .45), 0, .95)
    : raw;
  if (amount > 0) {
    pigment.uTint = [pigment.uTint[0], pigment.uTint[1], pigment.uTint[2], q8(pigment.uTint[3] * (1 - amount))];
    pigment.uLift = pigment.uLift * (1 - amount);
  }
  let values = pigment;
  let fold = 0;
  if (style.tapOptics > 0) {
    const lift = clamp(Math.max(formation, transit * style.tapOptics), 0, 1);
    values = {...lerpStyle(style, lift), uTint: pigment.uTint, uLift: pigment.uLift};
    // A tapped selector's own fold (Compose's GlassTabBarStyle.tapTransitFold; tapOpticsFold before it).
    const transitFold = style.tapTransitFold ?? style.tapOpticsFold;
    if (transitFold > 0 && !(heldTravel > 0 && formation >= .5)) {
      const t = clamp(transit * style.tapOptics, 0, 1);
      fold = (t > formation || (heldTravel === 0 && t > 0 && formation < .5)) ? t * clamp(transitFold, 0, 1) : 0;
    }
    const mirror = {uFoldCorners: DATA.fold.foldCorners, uRimMirror: DATA.fold.rimMirror,
      uRimMirrorGain: DATA.fold.rimMirrorGain};
    // The rim split (Compose glassSelectorMaterial, #73): the moving value in transit; a held lens's
    // split rises from the still value with its travel, and its ink takes a share of it.
    const moving = DATA.fold.movingDispersion;
    const split = DATA.fold.dispersion + (DATA.fold.heldMovingDispersion - DATA.fold.dispersion) * clamp(heldTravel, 0, 1);
    const transitClear = style.tapOpticsFold > 0 && style.touchLift ? smoothstep(.35, .75, transit) : 0;
    const lightCalm = style.bar.uSpecular === 0;
    const lightTapClear = lightCalm && style.touchLift ? smoothstep(.04, .28, transit) : 0;
    const anyClear = Math.max(transitClear, lightTapClear);
    if (fold > 0 && !formedHold) {
      if (anyClear > 0) {
        values = {...values, ...mirror, uProfile: style.lens.uProfile,
          uHeldLens: Math.max(values.uHeldLens, .95 * anyClear),
          uHeldEdgeTone: lightCalm && lightTapClear > 0 ? style.lens.uHeldEdgeTone : values.uHeldEdgeTone,
          uHeldMagnification: values.uHeldMagnification * (1 - DATA.fold.tapZoomCut * anyClear),
          uEdgeShadow: lightCalm ? values.uEdgeShadow * (1 - .25 * lightTapClear) : values.uEdgeShadow,
          uFoldCorners: 1, uRimMirror: DATA.fold.rimMirror, uAberration: moving, uInkSplit: moving * DATA.fold.transitInkSplitShare};
      } else {
        values = {...values, ...mirror, uAberration: moving, uInkSplit: moving * DATA.fold.transitInkSplitShare,
          // The formed lens's family while formed past half, and for the rest of a tap that formed it (#70).
          uFoldCorners: DATA.fold.transitFoldCorners, uProfile: (formation >= .5 || formedTap ? values.uProfile : DATA.fold.measuredProfile)};
      }
    }
    // A held lens as it travels keeps its own, wider mirror band (#121); a clear tap without fold enters here too.
    else if (style.tapOpticsFold > 0 && (formation >= .5 || heldTravel > 0 || formedHold || anyClear > 0)) {
      const motionDrive = formedHold ? clamp(heldTravel, 0, 1) : clamp(Math.max(heldTravel, anyClear), 0, 1);
      const motionSplit = DATA.fold.dispersion + (DATA.fold.heldMovingDispersion - DATA.fold.dispersion) * motionDrive;
      // The glass's rim only: iOS's ink stays clean inside a held lens (#107). Dark glass; light holds were not measured for it.
      const rimSplit = lightCalm ? motionSplit : DATA.fold.dispersion +
        (DATA.fold.heldMovingDispersion - DATA.fold.dispersion) * Math.max(motionDrive, clamp(holdFringe, 0, 1));
      // #103: a lens formed by a hold keeps its identity (profile, restMap) and, once releasing, its outline tone through
      // release instead of snapping at 0.5, while its dispersion decays on iOS's faster rim rate (holdRim, 64/s).
      const rimScale = holdReleasing ? Math.max(clamp(holdRim, 0, 1), clamp(heldTravel, 0, 1)) : 1;
      const lens = formedHold ? {...values, uProfile: style.lens.uProfile, uRestMap: style.lens.uRestMap,
        uHeldEdgeTone: holdReleasing ? style.lens.uHeldEdgeTone : values.uHeldEdgeTone}
        : anyClear > 0 ? {...values, uProfile: style.lens.uProfile,
          uHeldLens: Math.max(values.uHeldLens, .95 * anyClear),
          uHeldEdgeTone: lightCalm && lightTapClear > 0 ? style.lens.uHeldEdgeTone : values.uHeldEdgeTone,
          uHeldMagnification: values.uHeldMagnification * (1 - DATA.fold.tapZoomCut * anyClear),
          uEdgeShadow: lightCalm ? values.uEdgeShadow * (1 - .25 * lightTapClear) : values.uEdgeShadow} : values;
      values = {...lens, ...mirror,
        uRimMirror: heldTravel > 0 ? (DATA.fold.heldRimMirror ?? DATA.fold.rimMirror) : DATA.fold.rimMirror,
        uAberration: rimSplit * rimScale, uInkSplit: motionSplit * rimScale * DATA.fold.inkSplitShare};
    }
  }
  // The ink inside a clear tap bubble bends apart from the glass round it (Compose glassSelectorInkFold, #94): the content
  // pass draws the icon and the label out to the bubble's rim, and so for a lens let go in motion while it lands (#111).
  // Anywhere else the ink follows the glass.
  const inkOut = style.tapOptics > 0 && style.tapOpticsFold > 0 && style.touchLift
    && (formedHold ? flickLanding : transit > (style.bar.uSpecular === 0 ? .04 : .35));
  values = {...values, inkFoldCorners: !inkOut ? values.uFoldCorners : formedHold ? DATA.fold.flickFoldCorners : DATA.fold.transitFoldCorners};
  // 1 is the continuous held ink map; 0 to -1 the seamed one, by how far the lens is the dark bar's (LiquidGlass.kt).
  if (values.uHeldInk < .5) values.uHeldInk = 0 - darkLensShare(values);
  const uFormation = style.tapOpticsFold > 0 && heldTravel > 0
    ? clamp(heldTravel * style.tapOpticsFold, 0, 1) : fold;
  return {values, uFormation: clamp(uFormation, 0, 1)};
}

/**
 * The Calm bar's material, lengths in dp. Its held lift follows the selector's formation, or, where
 * the style lifts for any touch (GlassTabBarStyle.touchLift), the larger of that and `touch`
 * (the navigation's touch amount), and its rim highlight pulsing with the navigation's `rimPulse` (#111). `clarity` is how clear
 * the bar's glass is: 0 regular (the default), 1 clear, -1 tinted; `clear` is clarity 1. It moves what it moves on a surface
 * (controlInterior) and leaves the bar's own fields alone; the selector does not change with it.
 */
export function calmBarMaterial({dark = true, formation = 0, touch = 0, clarity = null, clear = false, rimPulse = 0} = {}) {
  const style = DATA.styles[dark ? 'dark' : 'light'];
  const lift = style.touchLift ? Math.max(formation, touch) : formation;
  const bar = style.bar, tintAmount = tintAmountOf({clarity, clear});
  const out = {...bar, uLift: bar.uLift + style.heldLift * clamp(lift, 0, 1)};
  if (tintAmount !== 50) {
    const interior = controlInterior(dark, tintAmount);
    Object.assign(out, interior.uniforms, {uTint: [...bar.uTint.slice(0, 3), interior.opacity]});
  }
  // #111: the tap-commit rim pulse, +15% cubic at the peak and a 0.75x dip below rest, on the bar's specular only.
  if (style.touchLift && bar.uSpecular > 0 && Math.abs(rimPulse) > 1e-3)
    out.uSpecular = Math.max(bar.uSpecular * (1 + (rimPulse > 0 ? .15 * rimPulse ** 3 : .75 * rimPulse)), 0);
  return out;
}

/**
 * The pill's blur (uBlur, dp) with the bar left round it, as Compose's glassPillBlur: all of it on the resting pill, which lies
 * PILL_INSET inside its bar, and the lens's own reach once the body meets the bar's edge. Heights are device px.
 */
const PILL_INSET = 4, LENS_BLUR = .5;
export function calmPillBlur(blur, pose, barHeight, density = 1) {
  const height = 2 * (Math.abs(pose.a[2]) * (pose.d[0] + pose.d[1] * pose.d[2]) + Math.abs(pose.a[3]) * pose.d[1]);
  return blur <= LENS_BLUR ? blur : LENS_BLUR + (blur - LENS_BLUR) * clamp((barHeight - height) / (2 * PILL_INSET * density), 0, 1);
}

/** Uniform values in device px for a density. */
export function calmMaterialUniforms(values, density = 1) {
  const out = {};
  for (const [key, value] of Object.entries(values)) {
    if (HOST.has(key)) continue;
    // The bar's top shade (#128) is [strength, reach dp]: only its reach is a length.
    out[key] = key === 'uTopShade' ? [value[0], value[1] * density] : DATA.dpFields.includes(key) ? value * density : value;
  }
  return out;
}
