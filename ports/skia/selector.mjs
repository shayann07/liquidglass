/**
 * Apache-2.0. The Calm navigation selector, ported from the Compose library's pose controller
 * (GlassPoseDynamics.kt, GlassPoseGeometry.kt and GlassTabBar's gesture driver). Pure motion
 * and geometry: no DOM, no Skia. A line-by-line translation verified against trajectories the
 * Kotlin controller exports (fixtures/selector-*.json); the Kotlin source is authoritative.
 *
 * Units: bar-local pixels (origin at the bar's top-left), seconds.
 */

const PI = Math.PI;
const clamp = (x, lo, hi) => Math.min(Math.max(x, lo), hi);
const smoothstep = (e0, e1, x) => { const u = clamp((x - e0) / (e1 - e0), 0, 1); return u * u * (3 - 2 * u); };

/** Authored presets; see GlassPoseSpec in the Compose library for every value's provenance. */
const DEFAULT_SPEC = Object.freeze({
  centreOmega: 40, centreZeta: 1, spineOmega: 90, spineZeta: 1,
  tapSpineOmega: 36, tapSpineZeta: .43, tapElongationSlots: .36, tapReferenceSpeed: 15,
  spineReleaseOmega: 32, shapeOmega: 32, shapeZeta: .72, pressureOmega: 45, pressureZeta: 1,
  tapPressureOmega: 0, pressureFallOmega: 14, formRiseOmega: 60, heldFormRiseOmega: 0, heldGrowthOmega: 0,
  formOmega: 18, formZeta: 1, holdThresholdSeconds: .12, referenceSpeed: 11.5,
  heldReferenceSpeed: 20, heldShapeReferenceSpeed: 0, heldShapeSpeedPower: 2,
  heldShapeGateOnly: false, heldElongationSpeed: 0, heldHeightOmega: 0, heldHeightZeta: 1,
  velocityTau: .035, referenceAcceleration: 26, elongationSlots: .5,
  acrossElongation: 0, stretchGain: 0, heldTravelStrain: 0, heldTravelStrainOmega: 10, maxStrain: .42, pullStrainPerDp: .0038,
  pullPressurePerDp: -.0007, pullOnsetDp: 12, pullMaxStrain: .12, pullFollow: .2,
  pullFollowCapRatio: .1, endTravelCapRatio: .08, pullTiltSeconds: .08, heldHeightRatio: 1.183,
  squeeze: .4, taperFromAcceleration: 0, taperFromVelocity: 0, maxTaper: 0,
  formFromMovement: .25, pressFormation: .3, maxAccommodationSlots: .2,
  accommodationFadeSpeed: 2.5, accommodationEngageSpeed: .35, accommodationReleaseSpeed: .8,
  accommodationDwellSeconds: .15, accommodationOmega: 16, admitPaddingDp: 6, admitInsetDp: 2,
  admitReleaseDp: 4, heldExcursionRatio: .5, graspFollowAcross: 1, graspOmega: 78,
  accelerationTau: .045, stopWindowSeconds: .04, travelOnly: false, releaseTravel: false,
  tapRecoilArea: false, heldTravelPressureOmega: 0, tapSpineLimitSlots: .36, tapAreaGain: 0,
  tapAreaOmega: 42, tapAreaReferenceSpeed: 2.4, tapBodyElongation: .15, tapSpineFallOmega: 12,
  tapAreaSpineOmega: 40, tapAreaSpineZeta: .38, tapAreaBodySpeed: 10.2, releaseImpactGain: 0,
  releaseEdgeAnchor: false, releaseRecoveryOmega: 0, releaseRecoveryZeta: 1,
  releaseTrailingEdge: false, releaseTrailingInOmega: 0, releaseTrailingInZeta: 1, releaseTrailingCarry: 1, releaseCarriedWidth: 0, releaseWallGive: 0,
  releaseTrailingStiffening: 0, releaseTrailingCap: 0, releaseMiddleLanding: false,
  releaseSquash: 0, releaseSquashHeld: 0, releaseSquashMiddle: 0, releaseSquashOmega: 14, releaseSquashZeta: .4,
  tapShortTripRate: 1, tapAppearanceArea: 0, tapAppearanceSpine: 0,
  tapAppearanceFallOmega: 0, releaseFormationSpeed: 0, releaseStillHoldSeconds: 0,
  releaseStillFadeOmega: 0,
  releaseMovingFadeOmega: 0, tapLongTripRate: 1, tapFarTripRate: 1, tapClockSlotDp: 0,
  tapEndWallReach: -1, tapEndWallKnee: .025, tapEndWallOneSided: false, tapEndWallBulge: 0,
  tapRecoilGain: 0, tapRecoilFrom: .81, tapRecoilOmega: 7.4, tapRecoilZeta: .9,
  heldEndWallReach: -1, heldEndWallKnee: .02,
  selectedPressSeconds: 0, selectedTapSeconds: 0, selectedTapFormation: 1,
  heldRecoilGain: 0, heldRecoilOmega: 13.7, heldRecoilZeta: .65, heldRecoilFollow: 8.5,
  tapKeepsFormedLens: false, tapDistanceLaw: false,
  heldSquircle: 0, squircleExponent: 3, heldSpineGrow: 0, heldRimFringe: 0,
});

/** GlassPoseSpec.Calm: CalmIndependent -> CalmVolume -> CalmEndpoint -> CalmImpact -> CalmFreeLanding -> Calm. */
export const CALM_SELECTOR_SPEC = Object.freeze({
  ...DEFAULT_SPEC,
  centreOmega: 24, spineOmega: 18, spineZeta: 1, tapSpineOmega: 26, tapSpineZeta: .45,
  tapElongationSlots: .36, tapReferenceSpeed: 10, spineReleaseOmega: 22, pressureOmega: 22,
  pressureFallOmega: 9.7, formRiseOmega: 75, formFromMovement: 1, tapPressureOmega: 45, heldHeightRatio: 1.183,
  heldReferenceSpeed: 8, heldShapeReferenceSpeed: 4, heldShapeSpeedPower: 2, heldShapeGateOnly: true,
  heldElongationSpeed: 2.5, heldHeightOmega: 18, heldHeightZeta: .4,
  elongationSlots: .053, squeeze: .14, pullStrainPerDp: 0,
  pullPressurePerDp: 0, pullFollow: 0, endTravelCapRatio: .08, maxAccommodationSlots: 0,
  travelOnly: true, releaseTravel: true, tapRecoilArea: true, heldTravelPressureOmega: 60,
  tapSpineLimitSlots: .45, tapAreaGain: .60, tapShortTripRate: .75, tapAppearanceArea: .53,
  tapAppearanceSpine: .13, tapAppearanceFallOmega: 33, releaseFormationSpeed: 3,
  graspOmega: 120, heldFormRiseOmega: 40, heldGrowthOmega: 120, pressFormation: 0, holdThresholdSeconds: .11,
  releaseTrailingEdge: true, releaseRecoveryOmega: 13.8, releaseMiddleLanding: true,
  releaseTrailingInOmega: 7.4, releaseTrailingInZeta: .34, releaseTrailingCap: 1.75, releaseTrailingCarry: .67, releaseCarriedWidth: .35, releaseWallGive: .35,
  releaseSquash: 15, releaseSquashHeld: 7.2, releaseSquashMiddle: 4, releaseSquashOmega: 12.6, releaseSquashZeta: .55,
  releaseTrailingStiffening: .5, releaseStillHoldSeconds: 0, releaseStillFadeOmega: 36, releaseMovingFadeOmega: 20,
  tapLongTripRate: 1.2, tapFarTripRate: 1.1, tapClockSlotDp: 262 / 3,
  tapEndWallReach: .068, tapEndWallKnee: .015, tapEndWallBulge: .20, tapSpineFallOmega: 15, tapRecoilGain: 1.9,
  heldEndWallReach: .20, heldEndWallKnee: .02,
  selectedPressSeconds: .045, selectedTapSeconds: .225, selectedTapFormation: .8,
  heldRecoilGain: 1.45, heldRecoilOmega: 13.7, heldRecoilZeta: .65, heldRecoilFollow: 8.5,
  tapKeepsFormedLens: true, tapDistanceLaw: true,
  heldSquircle: .4, squircleExponent: 2.7, heldSpineGrow: .019, heldRimFringe: .4,
});

const MODE = Object.freeze({Rest: 'rest', TapTransit: 'tap', PressPending: 'pending', Held: 'held', Released: 'released'});
const CONTOUR_SAMPLES = 256, QUIET_PX = .02, QUIET_STEPS = 8, CONTACT_TOLERANCE = .05;
const MAX_CONTACT_ITERATIONS = 24, MAX_CONTACT_STEP = 12, MAX_CONTACT_PRESSURE_STEP = .06;
const CONTACT_REGAIN_MARGIN = 0, CONTACT_REGAIN_ACCOMMODATION = 1, ACCOMMODATION_RESOLVE_PX = 1;
const ACCOMMODATION_RESOLVE_PRESSURE = .01, COVERAGE_EPSILON = .5, CONTACT_REGAIN_FORMATION = .02;
// #103: critical fall rates (per second) of a released hold's fill/lean/reach, chromatic rim and still-release outline pressure (IMG_6756: 21/s, 64/s, 46/s).
const HOLD_LOOK_FALL_OMEGA = 23, HOLD_RIM_FALL_OMEGA = 64, STILL_PRESSURE_FALL_OMEGA = 46;
const WALL_CUSHION_SCALE = .18, WALL_CUSHION_OMEGA = 32, WALL_CUSHION_SQUIRCLE = .85, WALL_CUSHION_EXPONENT = 3.4;
const HELD_SIDE_SLOTS = .2, HELD_SIDE_OMEGA = 40, HELD_RECOIL_RISE = .44, HELD_RECOIL_RELEASED_OMEGA = 14.3;
const HELD_TURN_SLOTS = 2.6, HELD_RUN_SECONDS = .19, HELD_TURN_SECONDS = .27, HELD_TURN_OMEGA = 7;
const WALL_REBOUND_HELD_DECAY = 2.6, WALL_REBOUND_DECAY = 14, WALL_REBOUND_PRESSURE = .020, WALL_REBOUND_RELEASE_SPAN = .35;
const REGRAB_FORMATION = .15, GEOMETRY_EPSILON = 1e-3, BEVEL_RATIO = .6, WALL_PULL_HEIGHTS = 20, RELEASE_IMPACT_REACH = .3, RELEASE_STILL_SLOTS = .5;
// A throw's landing (#95): the trailing edge's cap and damping by lift speed, and touch to lift for the squash.
const RELEASE_TRAIL_CAP_RISE = 6, RELEASE_TRAIL_SLOW_SLOTS = 4.2, RELEASE_TRAIL_FAST_SLOTS = 7, RELEASE_TRAIL_SLOW_ZETA = .7;
const RELEASE_FLICK_SECONDS = .36, RELEASE_HOLD_SECONDS = .47;
// The colours of a hold's rim as it starts (#107).
const HOLD_FRINGE_START = .6, HOLD_FRINGE_KEEP = .17, HOLD_FRINGE_SETTLED = .38;

const f32 = Math.fround;
class Spring {
  constructor(value = 0, velocity = 0) { this.value = value; this.velocity = velocity; this.target = value; }
  snapTo(x) { this.value = x; this.target = x; this.velocity = 0; }
  step(dt, omega, zeta) {
    dt = f32(dt); omega = f32(omega);
    if (dt <= 0 || omega <= 0) return;
    const d = f32(f32(this.value) - f32(this.target)), v = f32(this.velocity);
    if (d === 0 && v === 0) return;
    const z = f32(clamp(zeta, 0, 1));
    if (z >= f32(.9999)) {
      const e = f32(Math.exp(f32(-omega * dt))), odt = f32(omega * dt);
      const dNew = f32(e * f32(f32(f32(1 + odt) * d) + f32(dt * v)));
      const vNew = f32(e * f32(f32(f32(1 - odt) * v) - f32(f32(f32(omega * omega) * dt) * d)));
      this.value = f32(f32(this.target) + dNew); this.velocity = vNew;
    } else {
      const a = f32(z * omega), b = f32(omega * f32(Math.sqrt(f32(1 - f32(z * z))))), e = f32(Math.exp(f32(-a * dt)));
      const bdt = f32(b * dt), cb = f32(Math.cos(bdt)), sb = f32(Math.sin(bdt));
      const dNew = f32(e * f32(f32(d * cb) + f32(f32(f32(v + f32(a * d)) * sb) / b)));
      const vNew = f32(e * f32(f32(v * cb) - f32(f32(f32(f32(a * v) + f32(f32(omega * omega) * d)) * sb) / b)));
      this.value = f32(f32(this.target) + dNew); this.velocity = vNew;
    }
  }
}

function boundedTravel(travel, limit) {
  if (!Number.isFinite(limit)) return travel;
  if (limit <= 0) return 0;
  const cap = Math.max(limit, 1e-3);
  return cap * Math.tanh(travel / cap);
}
function anchoredTravel(value, lower, upper, limit) {
  if (value < lower) return lower + boundedTravel(value - lower, limit);
  if (value > upper) return upper + boundedTravel(value - upper, limit);
  return value;
}
function heldPressure(ratio, barHeight, referenceHeight) {
  if (referenceHeight <= 1e-4 || barHeight <= 1e-4) return 0;
  return Math.log((ratio * barHeight) / referenceHeight);
}

/**
 * The bar as the selector sees it (buildGlassSelectorBar, pose path). Pixels. `inset` is the
 * item row's horizontal padding, `pillWidth` the resting selector width (default: one slot),
 * `pillInset` the bar showing above and below the resting selector, `density` px per dp.
 * `slotWidth` (GlassTabBarStyle.slotWidth): equal slots of that width centred in the bar, the end
 * tabs closed up until their pill sits `pillInset` inside the bar's end; omitted, the bar is
 * shared out inside `inset`.
 */
export function calmSelectorBar({width, height, count, inset = 6, pillWidth, pillInset = 4, density = 1, slotWidth}) {
  if (![width, height, inset, pillInset, density].every(Number.isFinite) || width <= 0 || height <= 0 ||
      !Number.isInteger(count) || count < 1 || density <= 0 || inset < 0 || pillInset < 0)
    throw new RangeError('Positive bar size, integer count and nonnegative insets required');
  const fixed = Number.isFinite(slotWidth) && slotWidth > 0;
  const slot = fixed ? slotWidth : Math.max((width - inset * 2) / count, 0);
  const pill = Number.isFinite(pillWidth) ? Math.max(pillWidth, slot) : slot;
  const fixedSlot = fixed ? slot : NaN, endReach = fixed ? pill / 2 + pillInset : 0;
  const first = fixed ? fixedCentre(width, count, slot, endReach, 0) : inset + slot / 2;
  const restHalfWidth = Math.min(pill / 2, Math.max(first - density, density));
  const pillHalfHeight = Math.min(height / 2 - pillInset, restHalfWidth);
  return Object.freeze({
    width, height, inset, count, cornerRadius: height / 2, baseHalfWidth: restHalfWidth,
    baseHalfHeight: pillHalfHeight, allowedHalfHeight: Math.max(pillHalfHeight, height / 2 - density),
    density, slotWidth: slot, fixedSlot, endReach,
  });
}
// glassFixedSlotCentre: equal slots centred in the bar, held endReach from either end.
function fixedCentre(width, count, slot, endReach, i) {
  const mid = width / 2, lo = Math.min(endReach, mid);
  return clamp(mid + (i - (count - 1) / 2) * slot, lo, width - lo);
}
export const centreOf = (bar, i) => bar.fixedSlot > 0
  ? fixedCentre(bar.width, bar.count, bar.fixedSlot, bar.endReach, i) : bar.inset + (i + .5) * bar.slotWidth;
/** The tab under `x`: the nearest centre for set slots, the slot under it otherwise. */
export function nearestTab(bar, x) {
  if (!(bar.fixedSlot > 0)) return clamp(Math.floor((x - bar.inset) / bar.slotWidth), 0, bar.count - 1);
  let i = 0;
  while (i < bar.count - 1 && x > (centreOf(bar, i) + centreOf(bar, i + 1)) / 2) i++;
  return i;
}

class Reference {
  constructor(a, r) { this.a = a; this.r = r; this.spine = a > GEOMETRY_EPSILON; }
  get width() { return 2 * (this.a + this.r); }
  get height() { return 2 * this.r; }
}

const newPose = () => ({cx: 0, cy: 0, p: 0, u: 0, v: 0, kx: 0, ky: 0, acc: 0, dx: 0, dy: 0});
const copyPose = (to, from) => Object.assign(to, from);
const resetPose = pose => Object.assign(pose, newPose());
const rho = pose => Math.sqrt(pose.u * pose.u + pose.v * pose.v);

/** GlassPoseFrame: the pose map's derived quantities for one frame. */
class Frame {
  constructor() {
    this.reference = new Reference(1, 1); this.a = [1, 0, 0, 1]; this.aInv = [1, 0, 0, 1];
    this.bx = 0; this.by = 0; this.spine = 0; this.radius = 0; this.maxAbsZ = 1; this.scaleX = 1;
    this.cx = 0; this.cy = 0; this.expP = 1; this.minStretch = 1; this.maxStretch = 1;
    this.cosTheta = 1; this.sinTheta = 0; this.halfSpine = 0;
    this.contourRef = null; this.contourPoints = null;
  }
  update(reference, pose) {
    this.reference = reference; this.cx = pose.cx; this.cy = pose.cy;
    const r = rho(pose); this.expP = Math.exp(pose.p);
    let h, s;
    if (r < 1e-3) { const r2 = r * r; h = 1 + r2 / 2 + r2 * r2 / 24; s = 1 + r2 / 6 + r2 * r2 / 120; }
    else { h = Math.cosh(r); s = Math.sinh(r) / r; }
    let ex = pose.dx, ey = pose.dy;
    if (ex * ex + ey * ey <= 1e-6) ex = reference.a * this.expP;
    if (reference.spine) ex += Math.max(pose.acc, 0);
    const dl = Math.sqrt(ex * ex + ey * ey);
    if (dl > 1e-3) {
      const c2 = ex / dl, s2 = ey / dl;
      this.cosTheta = Math.sqrt(Math.max((1 + c2) / 2, 0));
      const st = Math.sqrt(Math.max((1 - c2) / 2, 0)); this.sinTheta = s2 < 0 ? -st : st;
      this.halfSpine = dl;
    } else { this.cosTheta = 1; this.sinTheta = 0; this.halfSpine = 0; }
    const ct = this.cosTheta, sn = this.sinTheta, e = this.expP;
    const s00 = h + s * pose.u, s01 = s * pose.v, s11 = h - s * pose.u;
    this.a = [e * (ct * s00 - sn * s01), e * (ct * s01 - sn * s11), e * (sn * s00 + ct * s01), e * (sn * s01 + ct * s11)];
    const inv = 1 / e, i00 = h - s * pose.u, i01 = -s * pose.v, i11 = h + s * pose.u;
    this.aInv = [inv * (i00 * ct - i01 * sn), inv * (i00 * sn + i01 * ct), inv * (i01 * ct - i11 * sn), inv * (i01 * sn + i11 * ct)];
    if (reference.spine) {
      this.scaleX = 1; this.spine = Math.max(this.halfSpine * inv, 0); this.radius = reference.r;
      this.maxAbsZ = this.spine + this.radius;
    } else {
      this.scaleX = Math.exp(pose.acc); this.spine = Math.max(this.halfSpine * inv, 0) * this.scaleX;
      this.radius = reference.r;
      this.maxAbsZ = Math.max(this.scaleX * (this.halfSpine * inv + reference.r), Math.sqrt(this.spine ** 2 + this.radius ** 2));
    }
    const rs = Math.max(this.maxAbsZ, 1e-4); this.bx = pose.kx / rs; this.by = pose.ky / rs;
    const taper = Math.sqrt(pose.kx * pose.kx + pose.ky * pose.ky);
    this.minStretch = e * Math.exp(-r) * Math.max(1 - taper, 1e-3);
    this.maxStretch = e * Math.exp(r) * (1 + taper);
  }
  materialToZ(qx, qy, out) {
    const ref = this.reference;
    if (ref.spine) {
      const ell = this.spine - ref.a, phi = ref.a > GEOMETRY_EPSILON ? clamp(qx / ref.a, -1, 1) : 0;
      out[0] = qx + ell * phi; out[1] = qy;
    } else { out[0] = qx * this.scaleX; out[1] = qy; }
  }
  zToMaterial(zx, zy, out) {
    const ref = this.reference;
    if (ref.spine) {
      const ell = this.spine - ref.a;
      out[0] = Math.abs(zx) <= this.spine ? (this.spine > GEOMETRY_EPSILON ? zx * ref.a / this.spine : zx)
        : zx - (zx >= 0 ? ell : -ell);
      out[1] = zy;
    } else { out[0] = this.scaleX > 1e-6 ? zx / this.scaleX : zx; out[1] = zy; }
  }
  zToRendered(zx, zy, out) {
    const s = 1 + this.bx * zx + this.by * zy, fx = s * zx, fy = s * zy, a = this.a;
    out[0] = this.cx + a[0] * fx + a[1] * fy; out[1] = this.cy + a[2] * fx + a[3] * fy;
  }
  materialToRendered(qx, qy, out) { this.materialToZ(qx, qy, out); this.zToRendered(out[0], out[1], out); }
  renderedToZ(x, y, out) {
    const dx = x - this.cx, dy = y - this.cy, ai = this.aInv;
    const yx = ai[0] * dx + ai[1] * dy, yy = ai[2] * dx + ai[3] * dy;
    const h = this.bx * yx + this.by * yy, disc = 1 + 4 * h;
    if (disc < 0) { out[0] = yx; out[1] = yy; return false; }
    const lambda = 2 / (1 + Math.sqrt(disc)); out[0] = lambda * yx; out[1] = lambda * yy; return true;
  }
  /** Coverage distance only (negative inside), as the controller's probes use it. */
  coverage(x, y) {
    const z = [0, 0];
    if (!this.renderedToZ(x, y, z)) return Math.max(Math.hypot(z[0], z[1]), 1e-4);
    const zx = z[0], zy = z[1], ref = this.reference;
    let ex, ey, half, rad;
    if (ref.spine) { half = this.spine; rad = this.radius; ex = zx - clamp(zx, -half, half); ey = zy; }
    else {
      const q = [0, 0]; this.zToMaterial(zx, zy, q); half = ref.a; rad = ref.r;
      ex = q[0] - clamp(q[0], -half, half); ey = q[1];
    }
    const len = Math.sqrt(ex * ex + ey * ey), d = len - rad;
    let n0x = 0, n0y = 1;
    if (len > 1e-5) { n0x = ex / len; n0y = ey / len; }
    const s = 1 + this.bx * zx + this.by * zy;
    let j0 = s + zx * this.bx, j1 = zx * this.by, j2 = zy * this.bx, j3 = s + zy * this.by;
    if (!ref.spine) { j0 *= this.scaleX; j2 *= this.scaleX; }
    const a = this.a;
    const m0 = a[0] * j0 + a[1] * j2, m1 = a[0] * j1 + a[1] * j3, m2 = a[2] * j0 + a[3] * j2, m3 = a[2] * j1 + a[3] * j3;
    const det = m0 * m3 - m1 * m2, invDet = Math.abs(det) > 1e-9 ? 1 / det : 0;
    const gx = invDet * (m3 * n0x - m2 * n0y), gy = invDet * (-m1 * n0x + m0 * n0y);
    const gl = Math.sqrt(gx * gx + gy * gy);
    return gl > 1e-7 ? d / gl : d;
  }
  band() { return BEVEL_RATIO * this.radius * this.minStretch; }
  contour(n, into) {
    const ref = this.reference;
    if (this.contourRef !== ref || this.contourPoints.length !== n * 2) {
      this.contourRef = ref; this.contourPoints = new Float64Array(n * 2);
      for (let i = 0; i < n; i++) {
        const q = canonicalContourPoint(ref, i / n); this.contourPoints[i * 2] = q[0]; this.contourPoints[i * 2 + 1] = q[1];
      }
    }
    const out = [0, 0];
    for (let i = 0; i < n; i++) {
      this.materialToRendered(this.contourPoints[i * 2], this.contourPoints[i * 2 + 1], out);
      into[i * 2] = out[0]; into[i * 2 + 1] = out[1];
    }
  }
}

function canonicalContourPoint(ref, t) {
  const a = ref.a, r = ref.r, capLen = PI * r, runLen = 2 * a, total = 2 * capLen + 2 * runLen;
  if (total <= 1e-6) return [0, 0];
  let s = t * total;
  if (s < capLen) { const ang = -PI / 2 + (s / capLen) * PI; return [a + r * Math.cos(ang), r * Math.sin(ang)]; }
  s -= capLen;
  if (s < runLen) return [a - s, r];
  s -= runLen;
  if (s < capLen) { const ang = PI / 2 + (s / capLen) * PI; return [-a + r * Math.cos(ang), r * Math.sin(ang)]; }
  s -= capLen;
  return [-a + s, -r];
}

/** GlassPoseController, Calm-capable. Pointer facts in the bar frame; read state each frame. */
export class CalmSelectorController {
  constructor(spec = CALM_SELECTOR_SPEC) {
    this.spec = Object.freeze({...DEFAULT_SPEC, ...spec});
    this.pose = newPose(); this.velocity = newPose(); this.equilibrium = newPose();
    this.frame = new Frame(); this.reference = new Reference(1, 1); this.bar = null;
    this.mode = MODE.Rest; this.motionEnabled = true; this.started = false;
    this.form = new Spring(); this.transit = new Spring(); this.travel = new Spring(); this.holdFormedLatch = false; this.holdLookSpring = new Spring(); this.holdRimSpring = new Spring(); this.tapArea = new Spring();
    this.strainDrive = new Spring(); this.heldTravelDirection = 0; this.reversalInterval = 1;
    this.tapAreaActive = false; this.tapStartX = 0; this.tapDistance = 0; this.tapClearFloor = 0; this.holdCatchUpDist = 0; this.releaseImpactActive = false;
    this.tapFreeDx = 0; this.tapFreeDxVelocity = 0; this.tapWallEngaged = false; this.tapFormedLatch = false; this.tapFormedArmed = false;
    this.heldWallCx = 0; this.heldWallDx = 0; this.heldWallP = 0; this.recoilCx = 0; this.recoilDx = 0; this.recoilP = 0; this.heldRecoil = new Spring(); this.heldFollow = new Spring(); this.heldFollowing = false; this.heldSide = 0; this.heldRun = 0; this.heldTurning = 0; this.tapRecoil = new Spring(); this.tapRecoilTake = 0; this.tapRecoilSide = 1;
    this.tapPressed = false; this.tapPressSeconds = 0;
    this.wallCushion = new Spring(); this.wallCushionLast = 0; this.wallRebound = 0; this.wallCompression = 0;
    this.releaseEdge = new Spring(); this.releaseTrail = new Spring(); this.releaseEdgeActive = false; this.trailImpact = false;
    this.releaseSquash = new Spring(); this.releaseSquashP = 0; this.releaseSquashV = 0; this.releaseLiftSlots = 0; this.releaseSquashed = false; this.holdFormedAt = 0;
    // The side a two-edge landing leads with, and whether the hold has grown the lens to its height (heldHeightOmega).
    this.landingDirection = 1; this.heldGrown = false;
    this.releasedAt = 0; this.releasedStill = false;
    this.now = 0; this.pressStart = 0; this.downX = 0; this.downY = 0; this.downOnBody = false;
    this.pressEligible = false; this.pointerDownActive = false; this.lastSampleAt = 0;
    this.graspQx = 0; this.graspQy = 0; this.hasGrasp = false; this.graspY0 = 0; this.slowFor = 0;
    this.accommodating = false; this.releasedFromHold = false; this.graspX = new Spring(); this.graspY = new Spring();
    this.pointerX = 0; this.pointerY = 0; this.pointerVx = 0; this.pointerVy = 0; this.lastPointerX = 0;
    this.lastPointerY = 0; this.lastPointerTime = 0; this.hasPointerTime = false; this.pointerClockOrigin = 0;
    this.pointerSimulationOrigin = 0; this.accelX = 0; this.accelY = 0; this.lastVx = 0; this.lastVy = 0;
    this.restIndex = 0; this.requestedIndex = 0; this.interactionId = 0;
    this.itemLeft = []; this.itemRight = []; this.itemCentre = []; this.inkHalfHeight = 0;
    this.admitted = -1; this.admittedNeighbour = -1; this.accommodationDemand = 0;
    this.accommodationValid = false; this.accommodationGrasp = NaN; this.accommodationGraspY = NaN;
    this.accommodationPressure = NaN; this.contour = new Float64Array(CONTOUR_SAMPLES * 2);
    this.contactFailures = 0; this.solverFailed = false; this.lastGood = newPose();
    this.lastGoodVelocity = newPose(); this.hasLastGood = false; this.quietSteps = 0;
    this.lastPublished = newPose(); this.formLast = 0; this.probePose = newPose(); this.probeFrame = new Frame();
    this.derivFrame = new Frame(); this.scratchPose = newPose(); this.shapeVel = [0, 0];
  }

  get formation() { return clamp(this.form.value, 0, 1); }
  get transitAppearance() { return clamp(this.transit.value, 0, .95); }
  /** Compose's GlassPoseController.tapFormed: the tap in transit formed the selector past half and has not settled (#70). */
  get tapFormed() { return this.tapFormedLatch && (this.transit.value > 1e-4 || this.form.value > 1e-3); }
  /** GlassPoseController.holdFormed (#103): a hold formed the selector past half and has not let go; keeps the lens's identity through release. */
  get holdFormed() { return this.holdFormedLatch; }
  /** GlassPoseController.holdReleasing (#103): a formed hold is releasing back to rest. */
  get holdReleasing() { return this.holdFormedLatch && this.mode === MODE.Released && this.releasedFromHold; }
  /** GlassPoseController.flickLanding (#111): a formed hold let go while it travelled, still landing. */
  get flickLanding() { return this.holdReleasing && !this.releasedStill; }
  /** GlassPoseController.holdLook (#103): the formation a held lens's fill follows, falling at HOLD_LOOK_FALL_OMEGA after release. */
  get holdLook() { return Math.max(this.formation, clamp(this.holdLookSpring.value, 0, 1)); }
  /** GlassPoseController.holdRim (#103): the rim-dispersion scale of a released hold, falling at HOLD_RIM_FALL_OMEGA. */
  get holdRim() { return clamp(this.holdRimSpring.value, 0, 1); }
  /** GlassPoseController.holdFringe (#107): how far a held lens's rim split stands toward its travelling value without moving. */
  get holdFringe() {
    if (this.spec.heldRimFringe <= 0 || !this.holdFormedLatch) return 0;
    const settled = smoothstep(HOLD_FRINGE_KEEP, HOLD_FRINGE_SETTLED, this.now - this.holdFormedAt);
    return this.formation * (HOLD_FRINGE_START + (this.spec.heldRimFringe - HOLD_FRINGE_START) * settled);
  }
  get holdFringeSettling() {
    return this.spec.heldRimFringe > 0 && this.mode === MODE.Held && this.holdFormedLatch && this.now - this.holdFormedAt < HOLD_FRINGE_SETTLED;
  }
  /** GlassPoseController.wallShare: the wall cushion on a formed lens. */
  get wallShare() { return this.spec.heldEndWallReach >= 0 ? clamp(this.wallCushion.value, 0, 1) * this.formation : 0; }
  /** GlassPoseController.holdLean (#103): holdLook for accessory lean and reach, active while held or released, 0 for taps. */
  get holdLean() {
    const gate = this.mode === MODE.Held || this.mode === MODE.Released;
    return Math.max(gate ? this.formation : 0, clamp(this.holdLookSpring.value, 0, 1));
  }
  get holdLookSettling() { return this.mode !== MODE.Held && (this.holdLookSpring.value > 0 || this.holdRimSpring.value > 0); }
  get heldTravel() { return clamp(this.travel.value, 0, 1); }
  get isHeld() { return this.mode === MODE.Held; }
  get centreX() { return this.pose.cx; }
  get centreY() { return this.pose.cy; }
  get centreVelocityX() { return this.velocity.cx + (this.tapRecoilTake > 0 ? this.tapRecoilSide * .5 * this.tapRecoil.velocity : 0) - .5 * this.heldRecoil.velocity; }
  get isIdle() {
    return this.mode !== MODE.PressPending && !this.tapAreaActive && !(this.lateRelease >= 0) && this.transitAppearance < 1e-4 &&
      this.heldTravel < 1e-4 && this.quietSteps >= QUIET_STEPS && !this.holdLookSettling && !this.holdFringeSettling && this.strainDrive.value === 0 &&
      // A formation on its way to its target: a still hold's first steps are below the quiet threshold.
      Math.abs(this.form.target - this.form.value) < .001 &&
      Math.abs(this.wallCushion.target - this.wallCushion.value) < .001 && Math.abs(this.wallCushion.velocity) < .01 &&
      (this.mode === MODE.Held || (this.heldRecoil.value === 0 && this.heldRecoil.velocity === 0)) &&
      (this.wallRebound === 0 || (this.mode === MODE.Held && this.wallCompression > .25)) &&
      // A still release keeping its glass: nothing moves yet, but the formation still has to fall.
      !(this.mode === MODE.Released && this.releasedFromHold && this.releasedStill && this.form.value > .01 &&
        this.now - this.releasedAt < this.spec.releaseStillHoldSeconds + .15);
  }
  get squircle() {
    const f = this.formation, base = this.spec.heldSquircle * f;
    if (!(this.spec.heldEndWallReach >= 0)) return base;
    const cushion = clamp(this.wallCushion.value, 0, 1) * f;
    return base + Math.max(WALL_CUSHION_SQUIRCLE - base, 0) * cushion;
  }
  get squircleExponent() {
    if (!(this.spec.heldEndWallReach >= 0)) return this.spec.squircleExponent;
    return this.spec.squircleExponent + (WALL_CUSHION_EXPONENT - this.spec.squircleExponent) * clamp(this.wallCushion.value, 0, 1);
  }

  attach(bar, itemBounds = null, itemCentres = null, inkHalfHeight = this.inkHalfHeight) {
    const first = !this.bar;
    const relayout = first || !sameBar(this.bar, bar);
    this.bar = bar;
    if (this.inkHalfHeight !== Math.max(inkHalfHeight, 0)) this.accommodationValid = false;
    this.inkHalfHeight = Math.max(inkHalfHeight, 0);
    if (itemBounds && itemCentres && itemCentres.length) {
      for (let i = 0; i < itemCentres.length; i++) {
        if (this.itemLeft[i] !== itemBounds[i * 2] || this.itemRight[i] !== itemBounds[i * 2 + 1] ||
            this.itemCentre[i] !== itemCentres[i]) this.accommodationValid = false;
        this.itemLeft[i] = itemBounds[i * 2]; this.itemRight[i] = itemBounds[i * 2 + 1]; this.itemCentre[i] = itemCentres[i];
      }
      this.itemLeft.length = this.itemRight.length = this.itemCentre.length = itemCentres.length;
    }
    if (!relayout) return;
    const r = Math.max(bar.baseHalfHeight, 1);
    this.reference = new Reference(Math.max(bar.baseHalfWidth - r, 0), r);
    if (!first && this.started) { this.interactionId++; this.clearOwnership(); this.snapToRest(this.requestedIndex); }
  }

  snapToRest(index) {
    this.lateRelease = -1;
    this._stepDebt = 0;
    this.releaseEdgeActive = false; this.tapAreaActive = false; this.tapWallEngaged = false; this.tapFormedLatch = false; this.tapFormedArmed = false; this.tapDistance = 0; this.tapClearFloor = 0; this.holdCatchUpDist = 0; this.releaseImpactActive = false;
    this.holdFormedLatch = false; this.holdLookSpring.snapTo(0); this.holdRimSpring.snapTo(0);
    this.releaseSquash.snapTo(0); this.releaseSquashP = 0; this.releaseSquashV = 0;
    this.heldWallCx = 0; this.heldWallDx = 0; this.heldWallP = 0; this.clearHeldRecoil(); this.tapRecoil.snapTo(0); this.tapRecoilTake = 0; this.tapPressed = false;
    this.wallCushion.snapTo(0); this.wallCushionLast = 0; this.wallRebound = 0; this.wallCompression = 0;
    this.requestedIndex = index; this.restIndex = clamp(index, 0, Math.max(this.bar.count - 1, 0));
    resetPose(this.pose); resetPose(this.velocity);
    this.pose.cx = centreOf(this.bar, this.restIndex); this.pose.cy = this.bar.height / 2;
    this.tapStartX = this.pose.cx;
    this.pose.dx = this.reference.a; this.pose.dy = 0;
    this.form.snapTo(0); this.transit.snapTo(0);
    this.graspX.snapTo(this.pose.cx); this.graspY.snapTo(this.pose.cy); this.hasGrasp = false;
    this.admitted = -1; this.admittedNeighbour = -1; this.mode = MODE.Rest; this.started = true; this.solverFailed = false;
    this.frame.update(this.reference, this.pose); this.captureLastGood(); copyPose(this.lastPublished, this.pose);
    this.formLast = 0; this.quietSteps = QUIET_STEPS;
  }

  /** Takes the squash out of the pose, so the pressure spring only sees its own state. A lens caught again keeps it. */
  takeReleaseSquash() {
    if (this.mode === MODE.Released) { this.pose.p -= this.releaseSquashP; this.velocity.p -= this.releaseSquashV; }
    else this.releaseSquash.snapTo(0);
    this.releaseSquashP = 0; this.releaseSquashV = 0;
  }
  giveReleaseSquash(dt) {
    const q = this.releaseSquash;
    if (q.value === 0 && q.velocity === 0) return;
    q.step(dt, this.spec.releaseSquashOmega, this.spec.releaseSquashZeta);
    if (Math.abs(q.value) < .001 && Math.abs(q.velocity) < .02) q.snapTo(0);
    this.releaseSquashP = q.value; this.releaseSquashV = q.velocity;
    this.pose.p += q.value; this.velocity.p += q.velocity;
  }

  // GlassPoseController.holdAfterSeconds: on the selected tab the lens does not wait to tell a tap from a hold.
  get holdAfterSeconds() { return this.selectedPress && this.spec.selectedPressSeconds > 0 ? this.spec.selectedPressSeconds : this.spec.holdThresholdSeconds; }

  retarget(index) {
    if (index !== this.requestedIndex) { this.selectedPress = false; this.finishLateRelease(); }
    const n = Math.max(this.bar.count - 1, 0);
    if (index !== this.requestedIndex && this.mode !== MODE.Held && this.mode !== MODE.Released) {
      this.absorbTapRecoil(); this.tapPressed = this.pointerDownActive;
      this.tapStartX = this.pose.cx;
      this.tapDistance = Math.abs(centreOf(this.bar, clamp(index, 0, n)) - this.tapStartX);
      this.tapClearFloor = this.spec.tapDistanceLaw ? clamp(this.transit.value, 0, .95) : 0;
      // A new trip keeps the formed lens only if its own formation rises through half, not on the formation it inherits.
      this.tapFormedLatch = false; this.tapFormedArmed = this.formation < .5;
    }
    this.requestedIndex = index; this.restIndex = clamp(index, 0, n);
    if (Math.abs(this.pose.cx - centreOf(this.bar, this.restIndex)) >= .25) {
      this.quietSteps = 0; if (this.mode === MODE.Rest) this.mode = MODE.TapTransit;
    }
  }

  clearOwnership() {
    this.lateRelease = -1;
    this.releaseEdgeActive = false; this.releaseImpactActive = false; this.accommodationValid = false;
    this.pressEligible = false; this.pointerDownActive = false; this.hasGrasp = false; this.holdCatchUpDist = 0;
    this.clearHeldRecoil();
    this.pointerVx = 0; this.pointerVy = 0; this.accelX = 0; this.accelY = 0; this.admitted = -1; this.admittedNeighbour = -1;
  }

  pointerDown(x, y, eventSeconds, eligible) {
    const tapLens = this.lateRelease >= 0, home = centreOf(this.bar, this.restIndex);
    this.finishLateRelease(); this.takeOverHeldRecoil();
    this.selectedPress = eligible && Math.abs(x - home) <= this.bar.slotWidth / 2 && Math.abs(this.pose.cx - home) < this.bar.slotWidth * .1;
    this.releaseEdgeActive = false; this.releaseImpactActive = false;
    this.pressStart = this.now; this.pressEligible = eligible; this.pointerDownActive = true;
    this.downX = x; this.downY = y;
    this.frame.update(this.reference, this.pose);
    this.downOnBody = this.frame.coverage(x, y) <= 0 && this.frame.renderedToZ(x, y, [0, 0]);
    this.pointerX = x; this.pointerY = y; this.lastPointerX = x; this.lastPointerY = y;
    this.lastPointerTime = eventSeconds; this.pointerClockOrigin = eventSeconds; this.pointerSimulationOrigin = this.now;
    this.hasPointerTime = true; this.pointerVx = 0; this.pointerVy = 0; this.accelX = 0; this.accelY = 0;
    this.lastVx = 0; this.lastVy = 0; this.lastSampleAt = this.now; this.quietSteps = 0;
    const regrab = this.mode === MODE.Released && eligible && this.motionEnabled && this.form.value > REGRAB_FORMATION && (!tapLens || this.downOnBody);
    this.mode = MODE.PressPending; this.tapFormedLatch = false; this.tapFormedArmed = this.formation < .5;
    if (regrab) { this.acquireGrasp(x, y, this.downOnBody); this.mode = MODE.Held; }
  }

  pointerMove(x, y, eventSeconds) {
    const s = this.spec;
    if (s.travelOnly && this.hasPointerTime && Number.isFinite(eventSeconds)) {
      const eventTime = this.pointerSimulationOrigin + (eventSeconds - this.pointerClockOrigin);
      if (Number.isFinite(eventTime) && eventTime > this.now) this.advanceTo(eventTime);
    }
    this.pointerX = x; this.pointerY = y; this.lastSampleAt = this.now; this.quietSteps = 0;
    if (this.hasPointerTime) {
      const dt = eventSeconds - this.lastPointerTime;
      if (dt > 1e-5) {
        let vx;
        if (s.travelOnly && this.mode === MODE.Held && this.hasGrasp) {
          const o = [0, 0]; this.frame.materialToRendered(this.graspQx, this.graspQy, o);
          const offset = o[0] - this.pose.cx;
          vx = (this.anchoredCentre(x - offset) - this.anchoredCentre(this.lastPointerX - offset)) / dt;
        } else vx = (x - this.lastPointerX) / dt;
        const vy = (y - this.lastPointerY) / dt;
        const alpha = 1 - Math.exp(-dt / Math.max(s.accelerationTau, 1e-4));
        this.accelX += alpha * ((vx - this.lastVx) / dt - this.accelX);
        this.accelY += alpha * ((vy - this.lastVy) / dt - this.accelY);
        this.lastVx = vx; this.lastVy = vy;
        const va = 1 - Math.exp(-dt / Math.max(s.velocityTau, 1e-4));
        this.pointerVx += va * (vx - this.pointerVx); this.pointerVy += va * (vy - this.pointerVy);
        this.lastPointerX = x; this.lastPointerY = y; this.lastPointerTime = eventSeconds;
      }
    }
  }

  beginDrag(x, y) {
    this.pointerX = x; this.pointerY = y; this.quietSteps = 0;
    if (this.mode !== MODE.Held) { this.acquireGrasp(this.downX, this.downY, this.downOnBody); this.mode = MODE.Held; }
  }

  pointerUp(restIndex) {
    if (this.selectedPress && this.pointerDownActive && this.motionEnabled && restIndex === this.restIndex &&
      this.now - this.pressStart < this.spec.selectedTapSeconds && (this.mode === MODE.Held || this.mode === MODE.PressPending)) {
      this.tapPressSeconds = this.now - this.pressStart; this.lateRelease = restIndex; return;
    }
    this.release(restIndex);
  }
  // The lens a short tap on the selected tab raised goes now.
  finishLateRelease() {
    if (!(this.lateRelease >= 0)) return;
    const index = this.lateRelease, pressed = this.tapPressSeconds;
    this.lateRelease = -1; this.release(index); this.tapPressSeconds = pressed;
  }
  release(restIndex) {
    if (this.pointerDownActive) this.tapPressSeconds = this.now - this.pressStart;
    this.quietSteps = 0; this.interactionId++; this.requestedIndex = restIndex;
    this.restIndex = clamp(restIndex, 0, Math.max(this.bar.count - 1, 0));
    this.letHeldRecoilSwingOut();
    this.releasedFromHold = this.mode === MODE.Held; this.releasedAt = this.now;
    this.releasedStill = Math.abs(this.velocity.cx) < RELEASE_STILL_SLOTS * Math.max(this.bar.slotWidth, 1);
    const s = this.spec;
    const endTab = this.restIndex === 0 || this.restIndex === this.bar.count - 1;
    this.landingDirection = this.restIndex === 0 ? -1 : endTab || this.velocity.cx >= 0 ? 1 : -1;
    this.releaseImpactActive = this.releasedFromHold && (s.releaseImpactGain > 0 || s.releaseTrailingEdge) &&
      (endTab || s.releaseMiddleLanding) &&
      (Math.abs(this.velocity.cx) > this.reference.width * .6 || (s.releaseMiddleLanding && !this.releasedStill));
    this.mode = this.releasedFromHold ? MODE.Released : MODE.TapTransit;
    this.pressEligible = false; this.pointerDownActive = false; this.hasGrasp = false;
    this.pointerVx = 0; this.pointerVy = 0; this.accelX = 0; this.accelY = 0;
  }
  /** Another gesture took the finger: the body goes back at once. A tap on the selected tab is a pointerUp, which lets its lens form. */
  cancel(restIndex) { this.lateRelease = -1; this.release(restIndex); }

  acquireGrasp(x, y, onBody) {
    this.accommodationValid = false; this.absorbTapRecoil();
    this.frame.update(this.reference, this.pose);
    const z = [0, 0], q = [0, 0];
    this.frame.renderedToZ(x, y, z); this.frame.zToMaterial(z[0], z[1], q);
    const a = this.reference.a, r = Math.max(this.reference.r, 1e-3);
    let qx = q[0], qy = q[1];
    const ex = qx - clamp(qx, -a, a), len = Math.sqrt(ex * ex + qy * qy);
    if (len > r) { const sc = r / len; qx = clamp(qx, -a, a) + ex * sc; qy *= sc; }
    if (!onBody) { qx = 0; qy = (y - this.bar.height / 2) / this.frame.expP; }
    this.graspY0 = y; this.slowFor = 0; this.accommodating = false;
    this.graspQx = qx; this.graspQy = qy; this.hasGrasp = true;
    const o = [0, 0]; this.frame.materialToRendered(qx, qy, o);
    this.graspX.snapTo(o[0]); this.graspY.snapTo(o[1]);
    if (!onBody && this.spec.tapDistanceLaw) {
      this.graspX.velocity = this.velocity.cx; this.graspY.velocity = this.velocity.cy;
      this.holdCatchUpDist = Math.abs(x - o[0]);
    } else this.holdCatchUpDist = 0;
    this.graspX.target = x; this.graspY.target = y;
  }

  advanceFrameTo(time) {
    if (this.spec.travelOnly && time < this.now) return;
    const interval = time - (this._lastFrameTime ?? 0), prev = this._lastFrameInterval ?? 0;
    this._lastFrameTime = time; if (interval > 0) this._lastFrameInterval = interval;
    const fine = interval / (1 / 960), onGrid = Math.abs(fine - Math.round(fine)) * (1 / 960) <= 2e-5;
    this.advanceTo(time, .5, interval >= .004 && interval < .015 && !(prev >= .015) && !onGrid);
  }
  resumedFrameTime(previous) { return this.spec.travelOnly ? Math.max(previous, this.now) : previous; }

  advanceTo(time, maxCatchUpSeconds = .5, carryFineRemainder = false) {
    if (Number.isNaN(time)) return;
    if (time < this.now) {
      const shift = time - this.now; this._stepDebt = 0; this.now = time; this.pressStart += shift; this.lastSampleAt += shift;
      this.pointerSimulationOrigin += shift; return;
    }
    let remaining = time - this.now;
    if (remaining <= 0) return;
    if (!this.motionEnabled) { this.snapToRest(this.restIndex); this._stepDebt = 0; this.now = time; return; }
    if (remaining > maxCatchUpSeconds) {
      if (!this.pointerDownActive && (this.mode === MODE.Held || this.mode === MODE.PressPending)) {
        this.pointerVx = 0; this.pointerVy = 0; this.mode = MODE.Released;
      }
      remaining = maxCatchUpSeconds;
    }
    const s = this.spec;
    const maxStep = (this.releaseImpactActive || (s.tapAreaGain > 0 && this.tapDistance > .25 &&
      (this.mode === MODE.TapTransit || this.mode === MODE.PressPending))) ? 1 / 960 : 1 / 240;
    remaining += (this._stepDebt ?? 0); this._stepDebt = 0;
    const carry = carryFineRemainder && maxStep < 1 / 480;
    while (remaining > 1e-7) {
      if (carry && remaining > 2e-5 && remaining < maxStep - 2e-5) { this._stepDebt = remaining; break; }
      const dt = Math.min(remaining, maxStep);
      this.substep(dt); remaining -= dt; this.now += dt;
    }
    this.now = time;
  }

  stepState(dt, value, velocity, target, omega, zeta) {
    const sp = this._scratchSpring ??= new Spring();
    sp.value = value; sp.velocity = velocity; sp.target = target; sp.step(dt, omega, zeta);
    return [sp.value, sp.velocity];
  }
  anchoredCentre(x) {
    return anchoredTravel(x, centreOf(this.bar, 0), centreOf(this.bar, this.bar.count - 1), this.spec.endTravelCapRatio * this.bar.height);
  }
  // The held travel strain (heldTravelStrain) widens the rendered body by e^u; zero leaves it 1.
  strainScale() { return this.spec.heldTravelStrain > 0 ? Math.exp(this.pose.u) : 1; }
  deriveTapRadius(coupleTapArea) {
    const s = this.spec, bar = this.bar, pose = this.pose, vel = this.velocity, ref = this.reference;
    const r0 = ref.r, restArea = PI * r0 * r0 + 4 * ref.a * r0, barH = Math.max(bar.height, 1);
    const bulge = s.tapEndWallBulge;
    const spine = Math.hypot(pose.dx, pose.dy), spineVelocity = spine > 1e-5 ? (pose.dx * vel.dx + pose.dy * vel.dy) / spine : 0;
    if (coupleTapArea && s.tapDistanceLaw) {
      const coreArea = Math.max(this.tapArea.value, restArea * .5);
      const rCore = coreArea / (Math.sqrt(4 * ref.a * ref.a + PI * coreArea) + 2 * ref.a);
      const drCore = this.tapArea.velocity / Math.max((2 * PI * rCore + 4 * ref.a) * rCore, 1e-5) * rCore;
      const freeSp = this.tapWallEngaged ? Math.min(Math.max(this.tapFreeDx, 0), ref.a) : Math.min(spine, ref.a);
      const freeSpVel = this.tapWallEngaged ? (this.tapFreeDx < ref.a ? this.tapFreeDxVelocity : 0) : (spine < ref.a ? spineVelocity : 0);
      const wallShort = this.tapWallEngaged ? Math.max(freeSp - spine, 0) : 0;
      const wallShortVel = this.tapWallEngaged && freeSp > spine ? (freeSpVel - spineVelocity) : 0;
      const effSp = freeSp - .22 * wallShort;
      const effSpVel = freeSpVel - .22 * wallShortVel;
      const wallLift = this.tapWallEngaged && bulge > 0 ? bulge * Math.max(this.tapFreeDx - pose.dx, 0) / barH : 0;
      const wallLiftVel = this.tapWallEngaged && bulge > 0 && this.tapFreeDx > pose.dx ? bulge * (this.tapFreeDxVelocity - vel.dx) / barH : 0;
      const area = coreArea * (1 + wallLift);
      const areaVelocity = this.tapArea.velocity * (1 + wallLift) + coreArea * wallLiftVel;
      const radius = spine >= ref.a ? rCore * (1 + .35 * wallLift) : area / (Math.sqrt(4 * effSp * effSp + PI * area) + 2 * effSp);
      pose.p = Math.log(radius / r0);
      vel.p = spine >= ref.a
        ? (drCore * (1 + .35 * wallLift) + rCore * .35 * wallLiftVel) / Math.max(radius, 1e-5)
        : (areaVelocity - 4 * radius * effSpVel) / Math.max((2 * PI * radius + 4 * effSp) * radius, 1e-5);
      return;
    }
    const wallComp = coupleTapArea && this.tapWallEngaged && bulge > 0 ? Math.max(this.tapFreeDx - pose.dx, 0) / barH : 0;
    const areaScale = 1 + bulge * wallComp;
    const area = Math.max(this.tapArea.value * areaScale, restArea * .5);
    const areaVelocity = wallComp > 0
      ? this.tapArea.velocity * areaScale + this.tapArea.value * bulge * (this.tapFreeDxVelocity - vel.dx) / barH
      : this.tapArea.velocity;
    const radius = area / (Math.sqrt(4 * spine * spine + PI * area) + 2 * spine);
    pose.p = Math.log(radius / r0);
    vel.p = (areaVelocity - 4 * radius * spineVelocity) / Math.max((2 * PI * radius + 4 * spine) * radius, 1e-5);
  }
  // The trailing end's landing recoil (GlassPoseSpec.tapRecoilGain): it runs on past its rest while the leading end stays.
  applyTapRecoil(dt, driven) {
    const s = this.spec, pose = this.pose, target = centreOf(this.bar, this.restIndex);
    if (!s.tapDistanceLaw || !(s.tapRecoilGain > 0) || (this.mode !== MODE.TapTransit && this.mode !== MODE.PressPending)) return;
    if (driven) {
      this.tapRecoilSide = target >= this.tapStartX ? 1 : -1;
      const along = clamp(1 - Math.abs(target - pose.cx) / this.tapDistance, 0, 1);
      this.tapRecoil.target = s.tapRecoilGain / s.tapRecoilOmega * smoothstep(s.tapRecoilFrom, 1, along) * Math.max(this.tapRecoilSide * this.velocity.cx, 0) *
        Math.min(1, 1.9 * this.reference.width / this.tapDistance);
    } else this.tapRecoil.target = 0;
    const finishing = this.tapRecoil.target < this.tapRecoil.value && this.tapRecoil.value < .04 * this.reference.width; // see GlassPoseDynamics
    this.tapRecoil.step(dt, finishing ? 4 * s.tapRecoilOmega : s.tapRecoilOmega, finishing ? 1 : s.tapRecoilZeta);
    const take = clamp(this.tapRecoil.value, 0, Math.max(2 * (pose.dx - .002), 0));
    this.tapRecoilTake = take; pose.cx += this.tapRecoilSide * .5 * take; pose.dx -= .5 * take;
  }

  // Another motion takes over: what the recoil took stays in the pose, and its speed joins the pose's own.
  absorbTapRecoil() {
    if (this.tapRecoilTake > 0) {
      this.velocity.cx += this.tapRecoilSide * .5 * this.tapRecoil.velocity; this.velocity.dx -= .5 * this.tapRecoil.velocity;
      if (this.tapAreaActive) { // the area carries on from the shortened body, or the next step would swell it back
        const ref = this.reference, r = ref.r * Math.exp(this.pose.p), spine = Math.hypot(this.pose.dx, this.pose.dy);
        this.tapArea.value = PI * r * r + 4 * Math.min(spine, ref.a) * r;
        this.tapWallEngaged = false; this.tapFreeDx = this.pose.dx; this.tapFreeDxVelocity = this.velocity.dx;
      }
    }
    this.tapRecoil.snapTo(0); this.tapRecoilTake = 0;
  }

  applyTapEndWall(targetX, dt) {
    const s = this.spec, bar = this.bar, pose = this.pose, vel = this.velocity, ref = this.reference;
    if (!(s.tapEndWallReach >= 0) || bar.count < 2) return;
    const side = this.restIndex === bar.count - 1 ? 1 : this.restIndex === 0 ? -1 : 0;
    if (side === 0) return;
    const limit = targetX + side * (ref.r + ref.a + s.tapEndWallReach * bar.height);
    const excess = side * (pose.cx + side * this.landingHalfWidth() - limit);
    if (excess <= 0) return;
    const far = s.tapDistanceLaw ? 0 : clamp(this.tapDistance / Math.max(bar.slotWidth, 1) - 2, 0, 1);
    const share = Math.min(dt * 960, 1) * (1 - far * far * (3 - 2 * far));
    if (share <= 0) return;
    this.tapWallEngaged = true;
    const knee = Math.max(s.tapEndWallKnee * bar.height, 1e-3), taken = share * excess * excess / (excess + knee), eu = this.strainScale();
    if (s.tapEndWallOneSided) { pose.dx -= .5 * taken / eu; pose.cx -= side * .5 * taken; } else pose.dx -= taken / eu;
    if (vel.dx > 0) vel.dx *= 1 - share * excess / (excess + knee);
    this.deriveTapRadius(true);
  }
  // GlassPoseDynamics.stepHeldRecoil: the finger's smoothed speed change drives the lens's trailing end.
  stepHeldRecoil(dt) {
    const s = this.spec;
    if (this.mode !== MODE.Held && (this.heldRecoil.value !== 0 || this.heldRecoil.velocity !== 0)) {
      this.heldRecoil.step(dt, HELD_RECOIL_RELEASED_OMEGA, s.heldRecoilZeta);
      if (Math.abs(this.heldRecoil.value) < .05 && Math.abs(this.heldRecoil.velocity) < 1) this.clearHeldRecoil();
      return;
    }
    if (!(s.heldRecoilGain > 0) || this.mode !== MODE.Held || !this.hasGrasp || !this.motionEnabled) return;
    const finger = this.anchoredCentre(this.pointerX - this.graspQx);
    if (!this.heldFollowing) { this.heldFollow.snapTo(finger); this.heldFollowing = true; }
    // A finger that turns round without stopping: the recoil fades, and the next stroke starts little of it.
    const run = this.pointerVx / Math.max(this.bar.slotWidth, 1), turns = this.heldRun * run < 0;
    if (turns) this.heldTurning = Math.max(this.heldTurning, clamp(Math.min(Math.abs(run), Math.abs(this.heldRun)) / HELD_TURN_SLOTS, 0, 1));
    if (Math.abs(run) >= Math.abs(this.heldRun) || turns && Math.abs(run) > .2 * HELD_TURN_SLOTS) this.heldRun = run;
    else this.heldRun *= Math.exp(-dt / HELD_RUN_SECONDS);
    this.heldTurning *= Math.exp(-dt / HELD_TURN_SECONDS);
    const keep = Math.exp(-dt * HELD_TURN_OMEGA * this.heldTurning);
    this.heldRecoil.value *= keep; this.heldRecoil.velocity *= keep;
    const before = this.heldFollow.velocity;
    this.heldFollow.target = finger; this.heldFollow.step(dt, s.heldRecoilFollow, 1);
    this.heldRecoil.velocity += s.heldRecoilGain * (1 - this.heldTurning) * (this.heldFollow.velocity - before);
    this.heldRecoil.step(dt, s.heldRecoilOmega, s.heldRecoilZeta);
    const speed = clamp(this.heldFollow.velocity / Math.max(this.bar.slotWidth, 1) / HELD_SIDE_SLOTS, -1, 1);
    this.heldSide += (Math.sign(speed) - this.heldSide) * (1 - Math.exp(-dt * HELD_SIDE_OMEGA * Math.abs(speed)));
  }
  letHeldRecoilSwingOut() {
    if (!this.motionEnabled) return this.clearHeldRecoil();
    this.heldFollow.snapTo(0); this.heldFollowing = false; this.heldRun = 0; this.heldTurning = 0;
  }
  // A new touch finds the lens as it stands and moves.
  takeOverHeldRecoil() {
    if (this.mode === MODE.Held || (this.heldRecoil.value === 0 && this.heldRecoil.velocity === 0)) return;
    this.velocity.cx -= .5 * this.heldRecoil.velocity; this.velocity.dx += .5 * this.heldSide * this.heldRecoil.velocity;
    this.clearHeldRecoil();
  }
  clearHeldRecoil() {
    this.recoilCx = 0; this.recoilDx = 0; this.recoilP = 0;
    this.heldRecoil.snapTo(0); this.heldFollow.snapTo(0); this.heldFollowing = false; this.heldSide = 0; this.heldRun = 0; this.heldTurning = 0;
  }
  // Takes `take` off the capsule's width; the radius rises to keep its area, or `rise` of that.
  narrow(take, rise) {
    const pose = this.pose, ref = this.reference, bar = this.bar, eu = this.strainScale();
    const r = ref.r * Math.exp(pose.p), acc = Math.max(pose.acc, 0), sp = pose.dx + acc, half = (r + sp) - .5 * take / eu;
    if (half <= 1) return false;
    const wallGain = .42 + .36 * clamp(take / (.18 * Math.max(bar.height, 1)), 0, 1);
    const takenSp = Math.min(sp, (1 - wallGain) * .5 * take / eu);
    const area = PI * r * r + 4 * (sp - takenSp) * r, disc = 4 * half * half - (4 - PI) * area;
    const kept = disc > 0 ? Math.min((2 * half - Math.sqrt(disc)) / (4 - PI), half) : half;
    const radius = rise === 1 ? kept : r + rise * (kept - r);
    pose.dx = Math.max(half - radius - acc, .002); pose.p = Math.log(radius / ref.r);
    return true;
  }
  applyHeldEndWall() {
    const pose = this.pose, cx = pose.cx, dx = pose.dx, p = pose.p;
    let recoil = 0;
    if (this.heldRecoil.value !== 0) {
      const wider = this.heldSide * this.heldRecoil.value;
      if (wider >= 0) { pose.dx += .5 * wider / this.strainScale(); pose.cx -= .5 * this.heldRecoil.value; }
      else if (this.narrow(-wider, HELD_RECOIL_RISE)) { pose.cx -= .5 * this.heldRecoil.value; if (this.mode === MODE.Held) recoil = -wider; }
    }
    this.recoilCx = pose.cx - cx; this.recoilDx = pose.dx - dx; this.recoilP = pose.p - p;
    const share = Math.max(this.pressHeldEndWall(), clamp(recoil / (WALL_CUSHION_SCALE * Math.max(this.bar.height, 1)), 0, 1));
    this.heldWallCx = pose.cx - cx - this.recoilCx; this.heldWallDx = pose.dx - dx - this.recoilDx; this.heldWallP = pose.p - p - this.recoilP;
    return share;
  }
  pressHeldEndWall() {
    const s = this.spec, bar = this.bar, pose = this.pose, ref = this.reference;
    if (!(s.heldEndWallReach >= 0) || this.mode !== MODE.Held || !this.hasGrasp || !this.motionEnabled) return 0;
    const side = pose.cx > bar.width / 2 ? 1 : -1;
    const eu = this.strainScale(), r = ref.r * Math.exp(pose.p), acc = Math.max(pose.acc, 0), sp = pose.dx + acc;
    const wall = (side > 0 ? bar.width : 0) + side * s.heldEndWallReach * bar.height;
    const excess = side * (pose.cx + side * (r + sp) * eu - wall);
    if (excess <= 0) return 0;
    const knee = Math.max(s.heldEndWallKnee * bar.height, 1e-3), take = excess * excess / (excess + knee);
    if (!this.narrow(take, 1)) return 0;
    pose.cx -= side * .5 * take;
    return clamp(take / (WALL_CUSHION_SCALE * Math.max(bar.height, 1)), 0, 1);
  }
  landingHalfWidth() { return (this.reference.r * Math.exp(this.pose.p) + this.pose.dx + Math.max(this.pose.acc, 0)) * this.strainScale(); }
  landingHalfWidthVelocity() {
    const eu = this.strainScale(), base = this.reference.r * Math.exp(this.pose.p) + this.pose.dx + Math.max(this.pose.acc, 0);
    return (this.reference.r * Math.exp(this.pose.p) * this.velocity.p + this.velocity.dx + (this.pose.acc > 0 ? this.velocity.acc : 0)) * eu +
      (eu !== 1 ? base * eu * this.velocity.u : 0);
  }

  substep(dt) {
    if (this.lateRelease >= 0 && this.now - this.pressStart >= this.spec.selectedTapSeconds) this.finishLateRelease();
    const s = this.spec, pose = this.pose, vel = this.velocity, eq = this.equilibrium, bar = this.bar, ref = this.reference;
    if (!this.motionEnabled && (this.mode === MODE.Held || this.mode === MODE.PressPending)) {
      this.interactionId++; this.clearOwnership(); this.mode = MODE.Rest;
    }
    if (this.recoilCx !== 0 || this.recoilDx !== 0 || this.recoilP !== 0) {
      pose.cx -= this.recoilCx; pose.dx -= this.recoilDx; pose.p -= this.recoilP;
      this.recoilCx = 0; this.recoilDx = 0; this.recoilP = 0;
    }
    if (this.heldWallCx !== 0 || this.heldWallDx !== 0 || this.heldWallP !== 0) {
      if (this.mode === MODE.Held) { pose.cx -= this.heldWallCx; pose.dx -= this.heldWallDx; pose.p -= this.heldWallP; }
      this.heldWallCx = 0; this.heldWallDx = 0; this.heldWallP = 0;
    }
    if (this.tapRecoilTake > 0 && (this.mode === MODE.TapTransit || this.mode === MODE.PressPending)) {
      pose.cx -= this.tapRecoilSide * .5 * this.tapRecoilTake; pose.dx += .5 * this.tapRecoilTake; this.tapRecoilTake = 0;
    } else if (this.tapRecoilTake > 0) this.absorbTapRecoil();
    const heldNow = this.motionEnabled && (this.mode === MODE.Held ||
      (this.mode === MODE.PressPending && this.pressEligible && this.now - this.pressStart >= this.holdAfterSeconds));
    const slot = Math.max(bar.slotWidth, 1);
    let vx, vy;
    if (this.mode === MODE.Held) {
      if (this.now - this.lastSampleAt > s.stopWindowSeconds) {
        const decay = Math.exp(-dt / .06);
        this.pointerVx *= decay; this.pointerVy *= decay; this.accelX *= decay; this.accelY *= decay;
      }
      vx = this.pointerVx; vy = this.pointerVy;
    } else if (this.mode === MODE.Released) { vx = s.releaseTravel ? vel.cx : 0; vy = 0; }
    else { vx = vel.cx; vy = vel.cy; }
    const nvx = vx / slot, nvy = s.travelOnly ? 0 : vy / slot;
    const speed2 = nvx * nvx + nvy * nvy, speed = Math.sqrt(speed2);
    const tapMotion = this.mode !== MODE.Held && (this.mode !== MODE.Released || s.releaseTravel);
    const maturingHold = s.tapDistanceLaw && this.mode === MODE.PressPending && this.pressEligible &&
      this.pointerDownActive && (this.now - this.pressStart) >= .062;
    const coupleTapArea = this.motionEnabled && s.tapAreaGain > 0 && this.tapDistance > .25 &&
      (this.mode === MODE.TapTransit || (this.mode === MODE.PressPending && !maturingHold));
    const tripProgress = this.tapDistance > .25 ? clamp(1 - Math.abs(centreOf(bar, this.restIndex) - pose.cx) / this.tapDistance, 0, 1) : 1;
    const tripBodies = this.tapDistance / Math.max(ref.width, 1);
    let tapClock = 1, tapRise = 0, pressRise = 1;
    if (coupleTapArea || maturingHold) {
      if (s.tapDistanceLaw) {
        // One clock for every trip length, pressed or lifted.
        tapClock = clamp(s.tapShortTripRate * 1.03, .5, 2);
      } else {
        // The trip is measured in slots of tapClockSlotDp when set (the recorded phone bar's), else in the bar's own (#70).
        const clockSlot = s.tapClockSlotDp > 0 ? s.tapClockSlotDp * Math.max(bar.density, 1e-3) : slot;
        const phase = clamp(this.tapDistance / clockSlot - 1, 0, 1), blend = phase * phase * (3 - 2 * phase);
        const shortRate = clamp(s.tapShortTripRate, .5, 1), longRate = clamp(s.tapLongTripRate, .5, 2);
        const far = clamp(this.tapDistance / clockSlot - 2, 0, 1), back = far * far * (3 - 2 * far);
        const farRate = clamp(s.tapFarTripRate, .5, 2);
        tapClock = shortRate + (longRate + (farRate - longRate) * back - shortRate) * blend;
      }
    }
    const tapShapeVx = vx / tapClock;
    const coupleReleaseArea = this.motionEnabled && this.releaseImpactActive && this.mode === MODE.Released;
    const coupleReleaseEdge = coupleReleaseArea && (s.releaseEdgeAnchor || s.releaseTrailingEdge) && s.travelOnly &&
      s.stretchGain === 0 && s.taperFromAcceleration === 0 && s.taperFromVelocity === 0 && ref.spine;
    const dir = this.landingDirection;
    if (coupleReleaseEdge && !this.releaseEdgeActive) {
      this.releaseEdge.value = pose.cx + dir * this.landingHalfWidth();
      this.releaseEdge.velocity = vel.cx + dir * this.landingHalfWidthVelocity();
      this.releaseEdge.target = centreOf(bar, this.restIndex) + dir * ref.width * .5;
      this.releaseTrail.value = pose.cx - dir * this.landingHalfWidth();
      this.releaseTrail.velocity = vel.cx - dir * this.landingHalfWidthVelocity(); this.trailImpact = false; this.releaseSquashed = false;
      this.releaseLiftSlots = Math.abs(vel.cx) / Math.max(bar.slotWidth, 1);
      this.releaseTrail.target = centreOf(bar, this.restIndex) - dir * ref.width * .5;
    }
    this.releaseEdgeActive = coupleReleaseEdge;
    const edgeVx = this.releaseEdge.velocity;
    const twoEdge = coupleReleaseEdge && s.releaseTrailingEdge;
    const coupleArea = coupleTapArea || (coupleReleaseArea && !s.releaseTrailingEdge);
    if (coupleArea && !this.tapAreaActive) {
      const radius = ref.r * Math.exp(pose.p), rawSp = Math.hypot(pose.dx, pose.dy);
      const spine = s.tapDistanceLaw && coupleTapArea ? Math.min(rawSp, ref.a) : rawSp;
      const spineVelocity = (s.tapDistanceLaw && coupleTapArea && rawSp >= ref.a) ? 0
        : (spine > 1e-5 ? (pose.dx * vel.dx + pose.dy * vel.dy) / spine : 0);
      this.tapArea.snapTo(PI * radius * radius + 4 * spine * radius);
      this.tapArea.velocity = (2 * PI * radius + 4 * spine) * radius * vel.p + 4 * radius * spineVelocity;
    }
    this.tapAreaActive = coupleArea;
    if (!coupleTapArea) this.tapWallEngaged = false;
    const distanceExcess = coupleTapArea ? Math.max(this.tapDistance / ref.width - 2, 0) : 0;
    const longTapDrive = 1 - Math.exp(-distanceExcess * distanceExcess / (distanceExcess + .5));
    const vRef = Math.max(this.mode === MODE.Held ? s.heldReferenceSpeed : tapMotion ? s.tapReferenceSpeed : s.referenceSpeed, 1e-3);
    const sv = speed2 / (vRef * vRef + speed2);
    let svShape = sv;
    if (this.mode === MODE.Held && s.heldShapeReferenceSpeed > 0) {
      const sn = speed2 > 1e-12 ? Math.exp(.5 * s.heldShapeSpeedPower * Math.log(speed2)) : 0;
      svShape = (s.heldShapeGateOnly ? 1 : sv) * sn / (Math.exp(s.heldShapeSpeedPower * Math.log(s.heldShapeReferenceSpeed)) + sn);
    }
    this.travel.target = this.motionEnabled && (this.mode === MODE.Held ||
      (this.mode === MODE.Released && this.releasedFromHold)) ? sv : 0;
    this.travel.step(dt, 60, 1);
    if (Math.abs(this.travel.value) < 1e-4 && Math.abs(this.travel.velocity) < .002 && this.travel.target === 0) this.travel.snapTo(0);
    const pressElapsed = this.now - this.pressStart;
    const pressResponse = heldNow ? (this.lateRelease >= 0 ? s.selectedTapFormation : 1)
      : (s.tapDistanceLaw && this.mode === MODE.PressPending && this.pressEligible && !this.downOnBody && this.tapDistance > .25
        ? .95 * smoothstep(.035, .090, pressElapsed)
        : (this.pointerDownActive && this.pressEligible ? s.pressFormation : 0));
    const formGate = s.tapDistanceLaw && coupleTapArea && !heldNow ? smoothstep(.06, .28, tripProgress) : 1;
    const svForm = s.tapDistanceLaw && coupleTapArea && !heldNow
      ? (() => { const fvx = nvx * 1.32, fs2 = fvx * fvx + nvy * nvy; return fs2 / (vRef * vRef + fs2); })()
      : sv;
    let formTarget;
    if (!this.motionEnabled) formTarget = 0;
    else if (this.mode === MODE.Released) {
      const v = s.releaseFormationSpeed;
      if (v > 0 && this.releasedFromHold) {
        const rs = vel.cx / slot;
        formTarget = this.releasedStill && this.now - this.releasedAt < s.releaseStillHoldSeconds
          ? this.form.value : Math.min(this.form.value, rs * rs / (v * v + rs * rs));
      }
      else formTarget = 0;
    } else formTarget = 1 - (1 - pressResponse) * (1 - s.formFromMovement * svForm * formGate);
    this.form.target = formTarget;
    const riseOmega = heldNow && s.heldFormRiseOmega > 0 ? s.heldFormRiseOmega : s.formRiseOmega;
    const fallOmega = this.mode === MODE.Released && this.releasedStill && s.releaseStillFadeOmega > 0
      ? s.releaseStillFadeOmega
      : this.mode === MODE.Released && !this.releasedStill && s.releaseMovingFadeOmega > 0 ? s.releaseMovingFadeOmega : s.formOmega;
    this.form.step(dt, formTarget > this.form.value ? riseOmega : fallOmega, s.formZeta);
    // A tap that formed the selector past half keeps the formed lens's family until it settles (#70).
    if (!s.tapKeepsFormedLens || !this.motionEnabled || this.mode === MODE.Held || this.mode === MODE.Released ||
      (this.transit.value <= .04 && this.form.value <= .02)) this.tapFormedLatch = false;
    else if (coupleTapArea && this.tapFormedArmed && this.formation >= .5) this.tapFormedLatch = true;
    if (this.formation < .5) this.tapFormedArmed = true; // this trip's formation has been below half
    // #103: keep the formed hold's lens identity through release and let fill/lean decay on iOS's slower curve.
    const holdMode = this.mode === MODE.Held || (this.mode === MODE.Released && this.releasedFromHold);
    if (!this.motionEnabled || !holdMode || (this.mode === MODE.Released && this.form.value <= 1e-3)) this.holdFormedLatch = false;
    else if (this.mode === MODE.Held && this.formation >= .5) {
      if (!this.holdFormedLatch) this.holdFormedAt = this.now;
      this.holdFormedLatch = true;
    }
    if (this.motionEnabled && this.mode === MODE.Held) { this.holdLookSpring.snapTo(this.formation); this.holdRimSpring.snapTo(this.formation); }
    else {
      this.holdLookSpring.target = 0; this.holdLookSpring.step(dt, HOLD_LOOK_FALL_OMEGA, 1);
      if (this.holdLookSpring.value < 1e-3 && Math.abs(this.holdLookSpring.velocity) < 1e-2) this.holdLookSpring.snapTo(0);
      if (this.motionEnabled && this.mode === MODE.Released && this.releasedFromHold && !this.releasedStill && this.formation >= .5) {
        this.holdRimSpring.snapTo(1);
      } else {
        this.holdRimSpring.target = 0; this.holdRimSpring.step(dt, HOLD_RIM_FALL_OMEGA, 1);
        if (this.holdRimSpring.value < 1e-3 && Math.abs(this.holdRimSpring.velocity) < 1e-2) this.holdRimSpring.snapTo(0);
      }
    }

    // ---- equilibria
    const formation = this.formation;
    const gain = this.motionEnabled ? 2 * s.stretchGain * Math.max(formation, .35) : 0;
    const denom = vRef * vRef + speed2;
    const density = Math.max(bar.density, 1e-3);
    const pullY = this.mode === MODE.Held && this.motionEnabled && this.hasGrasp ? this.graspY.value - this.graspY0 : 0;
    const distanceDp = Math.abs(pullY) / density;
    const effectiveDp = distanceDp * distanceDp / Math.max(distanceDp + s.pullOnsetDp, 1e-4);
    const strainLimit = Math.max(Math.min(s.pullMaxStrain, s.maxStrain * .95), 1e-4);
    const pullStrain = strainLimit * Math.tanh(s.pullStrainPerDp * effectiveDp / strainLimit);
    let pullU = 0, pullV = 0;
    if (pullStrain > 1e-5) {
      const tiltX = vx * s.pullTiltSeconds;
      const psi = Math.atan2(pullY, tiltX) - Math.atan2(this.frame.sinTheta, this.frame.cosTheta);
      pullU = pullStrain * Math.cos(2 * psi); pullV = pullStrain * Math.sin(2 * psi);
    }
    if (s.heldTravelStrain > 0) {
      // Sustained held travel builds the strain; a short flick releases before it has.
      let scrubSuppression = 1;
      if (this.mode === MODE.Held && this.motionEnabled) {
        this.reversalInterval += dt;
        const dir = Math.abs(nvx) > 0.1 ? (nvx > 0 ? 1 : -1) : 0;
        if (dir !== 0 && this.heldTravelDirection !== 0 && dir !== this.heldTravelDirection) {
          const rapid = this.reversalInterval < 0.28;
          const decay = rapid ? 0.40 : 0.85;
          this.strainDrive.value *= decay;
          this.strainDrive.velocity = 0;
          this.reversalInterval = 0;
        }
        if (dir !== 0) this.heldTravelDirection = dir;
        scrubSuppression = Math.max(0.15, Math.min(1, this.reversalInterval / 0.25));
      } else {
        this.heldTravelDirection = 0;
        this.reversalInterval = 1;
        scrubSuppression = 1;
      }
      const reboundRel = clamp((this.wallRebound - this.wallCompression) / WALL_REBOUND_RELEASE_SPAN, 0, 1);
      const reboundCarry = this.mode === MODE.Held ? clamp(this.wallRebound * reboundRel, 0, 1) : 0;
      const deepWall = smoothstep(.45, .85, this.wallCompression);
      const wallBrake = s.tapDistanceLaw && this.mode === MODE.Held ? (1 - .92 * deepWall) * (1 - .82 * reboundCarry) : 1;
      const strainTarget = this.mode === MODE.Held && this.motionEnabled ? svShape * formation * scrubSuppression * wallBrake : 0;
      this.strainDrive.target = strainTarget;
      const heldBraking = s.tapDistanceLaw && this.mode === MODE.Held && (speed < 3.5 || deepWall > .25) && this.reversalInterval > 0.12;
      const strainRise = s.tapDistanceLaw ? Math.max(s.heldTravelStrainOmega * 1.4, 14) : s.heldTravelStrainOmega;
      const strainOmega = strainTarget < this.strainDrive.value ? (heldBraking ? Math.max(s.heldTravelStrainOmega * 3.8, 38) : s.heldTravelStrainOmega) : strainRise;
      this.strainDrive.step(dt, strainOmega, 1);
      if (Math.abs(this.strainDrive.value) < 1e-4 && Math.abs(this.strainDrive.velocity) < .002 && this.strainDrive.target === 0) this.strainDrive.snapTo(0);
    }
    const maxHeldStrain = Math.min(s.heldTravelStrain, s.maxStrain * 0.80);
    const heldTravelU = Math.max(0, Math.min(s.heldTravelStrain * this.strainDrive.value, maxHeldStrain));
    eq.u = gain * (nvx * nvx - .5 * speed2) / denom + pullU + heldTravelU;
    eq.v = gain * (nvx * nvy) / denom + pullV;
    const held = heldPressure(s.heldHeightRatio, bar.height, ref.height);
    const reboundRelease = clamp((this.wallRebound - this.wallCompression) / WALL_REBOUND_RELEASE_SPAN, 0, 1);
    const reboundGuard = s.tapDistanceLaw && this.mode === MODE.Held ? clamp(1 - 1.35 * this.wallRebound * reboundRelease, .08, 1) : 1;
    const squeeze = this.mode === MODE.Held ? s.squeeze * svShape * reboundGuard : 0;
    const pullPressure = s.pullPressurePerDp * pullStrain / Math.max(s.pullStrainPerDp, 1e-4);
    const transitPressure = this.mode === MODE.TapTransit && s.tapPressureOmega > 0;
    const stillReleasePressure = this.mode === MODE.Released && this.releasedStill && s.releaseStillFadeOmega > 0;
    const pressureFormation = transitPressure || stillReleasePressure ? formTarget : formation;
    const formedSqueeze = s.heldTravelPressureOmega > 0 ? squeeze * pressureFormation : squeeze;
    const reboundPressure = this.mode === MODE.Held && this.wallRebound > 0 ? WALL_REBOUND_PRESSURE * this.wallRebound * reboundRelease * formation : 0;
    eq.p = this.motionEnabled ? held * pressureFormation - formedSqueeze + pullPressure + reboundPressure : 0;
    const recoilPressure = !coupleTapArea && transitPressure && s.tapRecoilArea && this.motionEnabled &&
      Math.hypot(pose.dx, pose.dy) < ref.a;
    if (recoilPressure) {
      const radius = ref.r * Math.exp(eq.p), restingSpine = ref.a, compressed = Math.hypot(pose.dx, pose.dy);
      if (compressed < restingSpine && radius > 0) {
        const area = PI * radius * radius + 4 * restingSpine * radius;
        const recovered = area / (Math.sqrt(4 * compressed * compressed + PI * area) + 2 * compressed);
        eq.p += Math.log(recovered / radius);
      }
    }
    const ax = this.accelX / slot, ay = this.accelY / slot, aMag = Math.sqrt(ax * ax + ay * ay);
    const aScale = Math.max(s.referenceAcceleration, 1e-3);
    if (this.motionEnabled) {
      eq.kx = s.taperFromAcceleration * ax / (aScale + aMag) + s.taperFromVelocity * nvx / (vRef + speed);
      eq.ky = s.taperFromAcceleration * ay / (aScale + aMag) + s.taperFromVelocity * nvy / (vRef + speed);
    } else { eq.kx = 0; eq.ky = 0; }
    if (this.mode === MODE.Held && this.motionEnabled) {
      if (speed < s.accommodationEngageSpeed) this.slowFor += dt;
      else if (speed > s.accommodationReleaseSpeed) { this.slowFor = 0; this.accommodating = false; }
      if (!this.accommodating && this.slowFor >= s.accommodationDwellSeconds) this.accommodating = true;
    } else { this.slowFor = 0; this.accommodating = false; }
    eq.acc = this.accommodating ? this.admittedSpine() : 0;
    let ex = ref.a;
    if (coupleTapArea) {
      const effWidth = s.tapDistanceLaw ? Math.min(ref.width, 1.38 * bar.height) : ref.width;
      const fraction = Math.abs(tapShapeVx) / Math.max(Math.abs(tapShapeVx) + s.tapAreaBodySpeed * ref.width, 1);
      const eighth = v => { const sq = v * v, f = sq * sq; return f * f; };
      const moving = eighth(fraction), still = eighth(1 - fraction);
      const oneSlot = 1 - smoothstep(.95, 1.50, tripBodies);
      const shortCompact = (.33 + .14 * oneSlot) + .20 * (1 - oneSlot) * smoothstep(.64, .86, tripProgress);
      if (s.tapDistanceLaw) {
        // The bubble stands up late in its trip, later on a short one, to 1.013 of its bar's height (Kotlin:
        // GlassTapBubbleHeightShare and the ramps beside its use).
        const longTrip = smoothstep(.95, 1.60, tripBodies);
        const riseEnv = smoothstep(.20, .60, tripBodies) * smoothstep(.72 - .50 * longTrip, .84 - .36 * longTrip, tripProgress) *
          smoothstep(.999 - .013 * longTrip, .975 - .057 * longTrip, tripProgress);
        tapRise = Math.max(.5 * bar.height * 1.013 - ref.r, 0) * riseEnv;
        // A quick tap's lens keeps its pill's height; the longer the finger stays, the more of the rise it gets, and
        // the lens is as long either way. A selection without a press rises in full.
        if (this.tapPressed) pressRise = smoothstep(.010, .045, this.pointerDownActive ? this.now - this.pressStart : this.tapPressSeconds);
        ex += tapRise * (1 - pressRise);
      }
      const longGain = .9 - .8 * smoothstep(.20, .45, tripProgress);
      const bodyGain = s.tapDistanceLaw ? shortCompact + (longGain - shortCompact) * smoothstep(2.8, 3.44, tripBodies) : 1;
      const moveDrive = moving / Math.max(moving + still, 1e-8);
      // A one-tab trip's stretch: larger for a quick tap, which does not get the height (Kotlin: shortArc).
      const shortArc = s.tapDistanceLaw ? (1 - .38 * pressRise) * oneSlot * smoothstep(.03, .24, tripProgress) * smoothstep(.85, .48, tripProgress) : 0;
      ex += s.tapBodyElongation * effWidth * (1 + .3 * longTapDrive) * bodyGain * Math.max(moveDrive, shortArc);
    } else if (!coupleReleaseArea && this.motionEnabled && speed2 > 1e-9) {
      const h2 = nvx * nvx, along = h2 / (vRef * vRef + h2);
      const t = this.mode === MODE.Held && s.heldShapeGateOnly ? speed2 / (s.heldElongationSpeed * s.heldElongationSpeed + speed2)
        : this.mode === MODE.Held && s.heldTravelPressureOmega > 0 ? along * (2 - along) : along;
      const holdBrake = s.tapDistanceLaw && this.mode === MODE.Held ? (1 - .65 * smoothstep(.45, .85, this.wallCompression)) * clamp(1 - .85 * this.wallRebound, .25, 1) : 1;
      ex += (maturingHold ? .16 : (tapMotion ? s.tapElongationSlots : s.elongationSlots * holdBrake)) * slot * t;
    }
    if (this.mode === MODE.Held && this.motionEnabled) ex += s.heldSpineGrow * bar.height * this.formation;
    eq.dx = ex; eq.dy = 0;

    // ---- step the shape states
    const heldDecel = s.tapDistanceLaw && this.mode === MODE.Held && (speed < 3.5 || this.wallCompression > .55) && this.reversalInterval > 0.12;
    for (const k of ['u', 'v', 'kx', 'ky']) {
      const uFast = k === 'u' && heldDecel && eq.u < pose.u ? Math.max(s.shapeOmega, 48) : s.shapeOmega;
      const uZeta = k === 'u' && heldDecel && eq.u < pose.u ? 1 : s.shapeZeta;
      [pose[k], vel[k]] = this.stepState(dt, pose[k], vel[k], eq[k], uFast, uZeta);
    }
    if (this.mode !== MODE.Held) this.heldGrown = false;
    const heldHeight = this.heldGrown && s.heldHeightOmega > 0;
    if (this.mode === MODE.Held && this.form.value >= .98 && Math.abs(eq.p - pose.p) < .06) this.heldGrown = true;
    let pressureRate;
    if (recoilPressure) pressureRate = Math.max(s.tapPressureOmega, 4 * s.tapSpineOmega);
    else if (heldHeight) pressureRate = s.heldHeightOmega;
    else if (this.mode === MODE.Held && s.heldTravelPressureOmega > 0 && eq.p < pose.p && speed2 > 1e-9) pressureRate = s.heldTravelPressureOmega;
    else if (heldDecel && s.heldTravelPressureOmega > 0 && eq.p > pose.p && pose.u > .02) pressureRate = Math.max(s.pressureOmega, 48);
    else if (transitPressure) pressureRate = s.tapPressureOmega;
    else if (stillReleasePressure && eq.p < pose.p) pressureRate = STILL_PRESSURE_FALL_OMEGA;
    else if (this.mode !== MODE.Held && eq.p < pose.p) pressureRate = s.pressureFallOmega;
    else if ((heldNow || maturingHold) && s.heldGrowthOmega > 0 && eq.p > pose.p && this.form.value < .98) pressureRate = s.heldGrowthOmega;
    else pressureRate = s.pressureOmega;
    this.takeReleaseSquash();
    if (!coupleArea) [pose.p, vel.p] = this.stepState(dt, pose.p, vel.p, eq.p, pressureRate, heldHeight ? s.heldHeightZeta : s.pressureZeta);
    this.giveReleaseSquash(dt);
    [pose.acc, vel.acc] = this.stepState(dt, pose.acc, vel.acc, eq.acc, s.accommodationOmega, 1);
    const twoSlotFall = s.tapDistanceLaw ? 1 - .18 * smoothstep(.95, 1.50, tripBodies) * (1 - smoothstep(2.05, 2.75, tripBodies)) : 1;
    let spo, spz;
    if (coupleReleaseArea && s.releaseRecoveryOmega > 0) spo = s.releaseRecoveryOmega;
    else if (coupleTapArea && eq.dx < pose.dx) spo = s.tapSpineFallOmega * tapClock * twoSlotFall;
    else if (coupleTapArea) spo = s.tapAreaSpineOmega * tapClock;
    else if (this.mode === MODE.Released) spo = s.spineReleaseOmega;
    else if (tapMotion) spo = s.tapSpineOmega;
    else spo = heldDecel && eq.dx < pose.dx ? Math.max(s.spineOmega, 48) : s.spineOmega;
    if (coupleReleaseArea && s.releaseRecoveryOmega > 0) spz = s.releaseRecoveryZeta;
    else if (coupleTapArea) spz = s.tapAreaSpineZeta;
    else if (tapMotion) spz = s.tapSpineZeta;
    else spz = s.spineZeta;
    // The spring's last ring, under 2 % of the pill's width, is not worth a quarter second of frames.
    const spineFinishing = coupleTapArea && s.tapDistanceLaw && tripProgress > .98 && Math.abs(pose.dx - eq.dx) < .02 * ref.width;
    [pose.dx, vel.dx] = this.stepState(dt, pose.dx, vel.dx, eq.dx, spineFinishing ? 3 * spo : spo, spineFinishing ? 1 : spz);
    [pose.dy, vel.dy] = this.stepState(dt, pose.dy, vel.dy, eq.dy, spo, spz);
    if (this.tapWallEngaged) {
      // The spine this tap would have had without the end wall; the transit appearance reads it (#70).
      const fo = eq.dx < this.tapFreeDx ? s.tapSpineFallOmega * tapClock * twoSlotFall : s.tapAreaSpineOmega * tapClock;
      [this.tapFreeDx, this.tapFreeDxVelocity] = this.stepState(dt, this.tapFreeDx, this.tapFreeDxVelocity, eq.dx, fo, spz);
    }
    this.clampShape();
    if (this.tapWallEngaged) {
      const maxSpine = ref.a + Math.max(s.elongationSlots, s.tapSpineLimitSlots) * Math.max(bar.slotWidth, 1);
      if (this.tapFreeDx > maxSpine) { this.tapFreeDxVelocity *= maxSpine / this.tapFreeDx; this.tapFreeDx = maxSpine; }
      if (s.tapDistanceLaw && this.tapFreeDx < ref.a && this.tapFreeDx < pose.dx) {
        pose.dx += (this.tapFreeDx - pose.dx) * (1 - Math.exp(-60 * dt)); // eased, so a trip taken over mid-recoil never steps
        vel.dx = Math.min(vel.dx, this.tapFreeDxVelocity);
      }
    } else { this.tapFreeDx = pose.dx; this.tapFreeDxVelocity = vel.dx; }
    if (coupleReleaseArea && pose.dx < .002) { pose.dx = .002; if (vel.dx < 0) vel.dx = 0; }
    if (coupleArea) {
      const r0 = ref.r, restArea = PI * r0 * r0 + 4 * ref.a * r0;
      const phaseSpeed = Math.abs(tapShapeVx) / Math.max(this.tapDistance, ref.width * .9);
      const q = phaseSpeed / Math.max(phaseSpeed + s.tapAreaReferenceSpeed, 1e-5);
      const excitation = q * q / Math.max(q * q + (1 - q) * (1 - q), 1e-8);
      const baseArea = restArea * (1 + s.tapAreaGain * (1 + longTapDrive) * excitation);
      let areaTarget = baseArea;
      if (coupleTapArea && s.tapDistanceLaw) {
        const rTarget = r0 + tapRise * pressRise;
        areaTarget = PI * rTarget * rTarget + 4 * ref.a * rTarget;
      }
      this.tapArea.target = coupleReleaseArea ? restArea : areaTarget;
      const areaOmega = coupleReleaseArea ? s.pressureFallOmega
        : s.tapDistanceLaw ? (areaTarget > this.tapArea.value ? 58 : 34)
        : s.tapAreaOmega * tapClock;
      this.tapArea.step(dt, areaOmega, 1);
      this.deriveTapRadius(coupleTapArea);
    }
    if (coupleTapArea && s.tapAppearanceArea > 0) {
      const restArea = PI * ref.r * ref.r + 4 * ref.a * ref.r;
      const extra = Math.max(this.tapArea.value / restArea - 1, 0), q = extra / s.tapAppearanceArea;
      const sdx = this.tapWallEngaged ? this.tapFreeDx : pose.dx, svx = this.tapWallEngaged ? this.tapFreeDxVelocity : vel.dx;
      const spine = Math.hypot(sdx, pose.dy), spineScale = s.tapAppearanceSpine * ref.width;
      const axial = spineScale > 0 ? Math.max(spine - ref.a, 0) / spineScale : 0;
      const axialVelocity = spineScale > 0 && spine > ref.a && spine > 1e-5 ? (sdx * svx + pose.dy * vel.dy) / (spine * spineScale) : 0;
      const raw = q * q + axial * axial, shoulder = clamp((raw - .85) / .2, 0, 1);
      const rawDemand = raw <= .85 ? raw : .85 + .2 * (shoulder - .5 * shoulder * shoulder);
      if (s.tapDistanceLaw) {
        if (this.transit.value < 1e-3) this.tapClearFloor = 0;
        const sig = smoothstep(.20, .60, tripBodies), clearStart = .04 + .15 * smoothstep(.95, 1.60, tripBodies), clearEnd = .28 + .22 * smoothstep(.95, 1.60, tripBodies), clearRamp = smoothstep(clearStart, clearEnd, tripProgress);
        const farTail = smoothstep(.95, 1.60, tripBodies), arrivalTail = smoothstep(.990, .920 - .10 * farTail, tripProgress);
        const floorCarry = this.tapClearFloor * smoothstep(.96, .72, tripProgress);
        const spatialDemand = .95 * sig * Math.max(clearRamp, floorCarry) * arrivalTail;
        const demand = clamp(Math.max(rawDemand * (1 - farTail * (1 - arrivalTail)) * Math.max(clearRamp, floorCarry), spatialDemand), 0, .95);
        this.transit.target = demand >= .94 && demand > this.transit.value ? .965 : demand;
        const omega = s.tapAppearanceFallOmega > 0 && demand < this.transit.value ? s.tapAppearanceFallOmega : 55;
        this.transit.step(dt, omega, 1);
        if (this.transit.value > .95) { this.transit.value = .95; if (this.transit.velocity > 0) this.transit.velocity = 0; }
      } else {
        const slope = raw <= .85 ? 1 : 1 - shoulder;
        this.transit.target = rawDemand;
        if (s.tapAppearanceFallOmega > 0 && rawDemand < this.transit.value) this.transit.step(dt, s.tapAppearanceFallOmega, 1);
        else {
          this.transit.value = rawDemand;
          this.transit.velocity = slope * 2 * (q / s.tapAppearanceArea * this.tapArea.velocity / restArea + axial * axialVelocity);
        }
      }
    } else {
      this.tapClearFloor = 0;
      this.transit.target = 0;
      const decayOmega = s.tapDistanceLaw && this.mode === MODE.Rest && s.tapAppearanceFallOmega > 0 ? s.tapAppearanceFallOmega : s.formOmega;
      this.transit.step(dt, decayOmega, 1);
      if (Math.abs(this.transit.value) < 1e-4 && Math.abs(this.transit.velocity) < .002) this.transit.snapTo(0);
    }

    // ---- the centre
    if (this.mode === MODE.Held && this.hasGrasp) {
      this.frame.update(ref, pose);
      const o = [0, 0]; this.frame.materialToRendered(this.graspQx, this.graspQy, o);
      const shapeX = o[0] - pose.cx, shapeY = o[1] - pose.cy;
      this.graspX.target = this.anchoredCentre(this.pointerX - shapeX) + shapeX;
      this.graspY.target = this.pointerY;
      let effectiveGraspOmega = s.graspOmega;
      if (this.holdCatchUpDist > 1) {
        const rem = Math.abs(this.graspX.target - this.graspX.value);
        const prog = clamp(1 - rem / this.holdCatchUpDist, 0, 1);
        const overSlots = Math.max(this.tapDistance / Math.max(bar.slotWidth, 1) - 1, 0);
        const startOmega = 58 - 36 * smoothstep(.05, .85, overSlots);
        const midOmega = startOmega + (42 - startOmega) * smoothstep(.22, .85, prog);
        if (rem <= 2.5 || prog >= .988) this.holdCatchUpDist = 0;
        else effectiveGraspOmega = midOmega + (s.graspOmega - midOmega) * smoothstep(.86, .988, prog);
      }
      this.graspX.step(dt, effectiveGraspOmega, 1); this.graspY.step(dt, effectiveGraspOmega, 1);
      const cap = Math.max(s.pullFollowCapRatio * bar.height, 1e-4), pull = this.graspY.value - this.graspY0;
      const response = Math.tanh(s.pullFollow * pull / cap), follow = boundedTravel(s.pullFollow * pull, cap);
      pose.cx = this.graspX.value - shapeX; pose.cy = this.graspY0 + follow - shapeY;
      this.updateShapeVelocity();
      vel.cx = this.graspX.velocity - this.shapeVel[0];
      vel.cy = s.pullFollow * (1 - response * response) * this.graspY.velocity - this.shapeVel[1];
    } else if (coupleReleaseEdge) {
      const leadBefore = this.releaseEdge.value;
      this.releaseEdge.step(dt, s.centreOmega, s.centreZeta);
      if (twoEdge) {
        const give = s.releaseWallGive * bar.height;
        const wall = (dir > 0 ? bar.width : 0) + dir * give * clamp(this.form.value, 0, 1);
        const wallVelocity = this.form.value > 0 && this.form.value < 1 ? dir * give * this.form.velocity : 0;
        if (give > 0) {
          if (dir * (this.releaseEdge.value - wall) > 0) {
            const from = dir * (leadBefore - wall) > 0 ? leadBefore : wall;
            const pull = Math.min(dir * (from - wall), WALL_PULL_HEIGHTS * bar.height * dt);
            this.releaseEdge.value = from - dir * pull;
            this.releaseEdge.velocity = from === wall ? wallVelocity
              : pull < dir * (from - wall) ? -dir * WALL_PULL_HEIGHTS * bar.height : wallVelocity;
          }
        } else if (dir * this.releaseEdge.velocity > 0 && dir * (this.releaseEdge.value - wall) > 0) {
          this.releaseEdge.value = dir * (leadBefore - wall) > 0 ? leadBefore : wall; this.releaseEdge.velocity = 0;
        }
        // The leading edge meets the bar's end: the impact takes the trailing edge's speed, once.
        if (!this.trailImpact && dir * (this.releaseEdge.value - (dir > 0 ? bar.width : 0)) >= -RELEASE_IMPACT_REACH * bar.height) {
          this.trailImpact = true; this.releaseTrail.velocity *= s.releaseTrailingCarry;
          if (!this.releaseSquashed) this.releaseSquash.velocity -= s.releaseSquash + (s.releaseSquashHeld - s.releaseSquash) *
            smoothstep(RELEASE_FLICK_SECONDS, RELEASE_HOLD_SECONDS, this.tapPressSeconds);
          this.releaseSquashed = true;
        }
        // A middle tab has no wall, but the lens is squashed there as well.
        if (!this.releaseSquashed && s.releaseSquashMiddle > 0 && this.restIndex > 0 && this.restIndex < bar.count - 1 &&
            dir * (this.releaseEdge.value - this.releaseEdge.target) >= -RELEASE_IMPACT_REACH * bar.height) {
          this.releaseSquashed = true;
          this.releaseSquash.velocity -= s.releaseSquashMiddle;
        }
        // Tabs far inside the bar never bring the edge to its end: nothing would take the width off again.
        const meetsEnd = (this.restIndex === 0 || this.restIndex === bar.count - 1) &&
          dir * (this.releaseEdge.target - (dir > 0 ? bar.width : 0)) > -RELEASE_IMPACT_REACH * bar.height;
        if (s.releaseCarriedWidth > 0 && !this.trailImpact && meetsEnd) {
          // Not at the end yet: the lens travels whole, so its trailing edge keeps the held width behind the pill's.
          const rest = this.releaseTrail.target;
          this.releaseTrail.target = rest - dir * s.releaseCarriedWidth * bar.height;
          this.releaseTrail.step(dt, s.centreOmega, s.centreZeta);
          this.releaseTrail.target = rest;
        } else if (s.releaseTrailingInOmega > 0 && dir * this.releaseTrail.velocity > 0) {
          const behind = Math.max(0, -dir * (this.releaseTrail.value - this.releaseTrail.target)) / Math.max(this.reference.width, 1);
          const capped = s.releaseTrailingCap > 0;
          const zeta = !capped ? s.releaseTrailingInZeta : RELEASE_TRAIL_SLOW_ZETA + (s.releaseTrailingInZeta - RELEASE_TRAIL_SLOW_ZETA) *
            smoothstep(RELEASE_TRAIL_SLOW_SLOTS, RELEASE_TRAIL_FAST_SLOTS, this.releaseLiftSlots);
          this.releaseTrail.step(dt, s.releaseTrailingInOmega * (1 + s.releaseTrailingStiffening * behind), zeta);
          if (capped && this.trailImpact) {
            const most = (s.releaseTrailingCap + RELEASE_TRAIL_CAP_RISE * behind) * Math.max(bar.slotWidth, 1);
            if (dir * this.releaseTrail.velocity > most) this.releaseTrail.velocity = dir * most;
          }
        } else this.releaseTrail.step(dt, s.releaseRecoveryOmega, s.releaseRecoveryZeta);
        const caps = ref.r * Math.exp(pose.p) + Math.max(pose.acc, 0);
        const capsVelocity = ref.r * Math.exp(pose.p) * vel.p + (pose.acc > 0 ? vel.acc : 0);
        const minimum = caps + .002, eu = this.strainScale();
        if (dir * (this.releaseEdge.value - this.releaseTrail.value) < 2 * minimum * eu) {
          this.releaseTrail.value = this.releaseEdge.value - dir * 2 * minimum * eu;
          this.releaseTrail.velocity = this.releaseEdge.velocity - dir * 2 * capsVelocity * eu;
        }
        // The edges are rendered extents; the strain scales the body by e^u along the bar.
        const half = dir * (this.releaseEdge.value - this.releaseTrail.value) * .5;
        pose.dx = half / eu - caps;
        vel.dx = (dir * (this.releaseEdge.velocity - this.releaseTrail.velocity) * .5 - (eu !== 1 ? half * vel.u : 0)) / eu - capsVelocity;
        pose.dy = 0; vel.dy = 0;
      }
      pose.cx = this.releaseEdge.value - dir * this.landingHalfWidth();
      vel.cx = this.releaseEdge.velocity - dir * this.landingHalfWidthVelocity();
      [pose.cy, vel.cy] = this.stepState(dt, pose.cy, vel.cy, bar.height / 2, s.centreOmega, s.centreZeta);
    } else {
      const tx = centreOf(bar, this.restIndex), ty = bar.height / 2;
      if (!this.motionEnabled) { pose.cx = tx; pose.cy = ty; vel.cx = 0; vel.cy = 0; }
      else {
        const co = s.centreOmega * tapClock;
        [pose.cx, vel.cx] = this.stepState(dt, pose.cx, vel.cx, tx, co, s.centreZeta);
        [pose.cy, vel.cy] = this.stepState(dt, pose.cy, vel.cy, ty, co, s.centreZeta);
        if (coupleTapArea) this.applyTapEndWall(tx, dt);
      }
    }
    if (coupleReleaseArea && !twoEdge) {
      const driverBefore = coupleReleaseEdge ? edgeVx : vx;
      const driverAfter = coupleReleaseEdge ? this.releaseEdge.velocity : vel.cx;
      const displacement = coupleReleaseEdge ? this.releaseEdge.target - this.releaseEdge.value : centreOf(bar, this.restIndex) - pose.cx;
      const toward = driverBefore * displacement >= 0, distance = Math.abs(displacement) / (ref.width * .25);
      const proximity = Math.exp(-distance * distance);
      if (toward) vel.dx -= s.releaseImpactGain * proximity * Math.max(Math.abs(driverBefore) - Math.abs(driverAfter), 0);
    }
    this.applyTapRecoil(dt, coupleTapArea);
    this.frame.update(ref, pose);

    // ---- contact
    let wantsContact;
    if (this.mode === MODE.TapTransit || this.mode === MODE.PressPending) wantsContact = !coupleTapArea && !maturingHold;
    else if (this.mode === MODE.Held) wantsContact = false;
    else if (this.mode === MODE.Released) wantsContact = !coupleReleaseArea && (!this.releasedFromHold || (
      this.form.value < CONTACT_REGAIN_FORMATION && pose.acc <= CONTACT_REGAIN_ACCOMMODATION && this.insideRestEnvelope(CONTACT_REGAIN_MARGIN)));
    else wantsContact = true;
    if (wantsContact) this.applyContact(); else this.solverFailed = false;

    this.stepHeldRecoil(dt);
    this.wallCompression = this.applyHeldEndWall();
    this.wallCushion.target = this.wallCompression;
    this.wallCushion.step(dt, WALL_CUSHION_OMEGA, 1);
    if (this.wallCushion.value < 1e-3 && Math.abs(this.wallCushion.velocity) < 1e-2 && this.wallCushion.target === 0) this.wallCushion.snapTo(0);
    if (this.wallCompression > .65 && this.wallCompression > this.wallRebound) this.wallRebound = this.wallCompression;
    else if (this.wallRebound > 0) {
      const pushingWall = this.mode === MODE.Held && this.wallCompression > .92 && (pose.cx < bar.width / 2 ? this.pointerVx <= 0 : this.pointerVx >= 0);
      const decay = pushingWall ? 0 : (this.mode === MODE.Held ? WALL_REBOUND_HELD_DECAY : WALL_REBOUND_DECAY);
      if (decay > 0) { this.wallRebound *= Math.exp(-decay * dt); if (this.wallRebound < 1e-3) this.wallRebound = 0; }
    }
    this.frame.update(ref, pose);
    const spineLength = Math.sqrt(pose.dx * pose.dx + pose.dy * pose.dy);
    this.captureLastGood(); this.recordQuiet();
    if (this.mode === MODE.PressPending && heldNow) { this.acquireGrasp(this.downX, this.downY, this.downOnBody); this.mode = MODE.Held; }
    if (this.mode === MODE.Released || this.mode === MODE.TapTransit) {
      const settled = Math.abs(pose.cx - centreOf(bar, this.restIndex)) < .25 && Math.abs(vel.cx) < 1.5 && Math.abs(vel.cy) < 1.5 &&
        rho(pose) < .005 && Math.abs(pose.p) < .005 && this.form.value < .01 && Math.abs(spineLength - ref.a) < .25 &&
        Math.abs(vel.dx) < 1.5 && Math.abs(vel.dy) < 1.5;
      const radiusError = ref.r * (Math.exp(pose.p) - 1);
      const visuallySettledArea = coupleArea && this.quietSteps >= QUIET_STEPS && Math.abs(pose.cx - centreOf(bar, this.restIndex)) < .125 &&
        Math.abs(pose.cy - bar.height / 2) < .125 && this.form.value < .01 &&
        Math.abs(spineLength - ref.a + radiusError) < .125 && Math.abs(radiusError) < .125;
      const radiusVelocity = ref.r * Math.exp(pose.p) * vel.p;
      const slowTapQuiet = Math.max(Math.abs(vel.cx), Math.abs(radiusVelocity), Math.abs(vel.dx + radiusVelocity)) < ref.width * .002;
      const recoilSettled = Math.abs(this.tapRecoil.value) < .1 && Math.abs(this.tapRecoil.velocity) < 1.5;
      const canFinish = recoilSettled && this.releaseSquash.value === 0 && (coupleTapArea && tapClock < 1 && (!s.tapDistanceLaw || tripBodies < 2.2) ? visuallySettledArea && slowTapQuiet : settled || visuallySettledArea);
      if (canFinish) {
        if (coupleArea) {
          const savedT = this.transit.value, savedTv = this.transit.velocity;
          this.snapToRest(this.restIndex);
          if (s.tapDistanceLaw && savedT >= 1e-4) { this.transit.value = savedT; this.transit.velocity = savedTv; this.transit.target = 0; }
        }
        else { this.mode = MODE.Rest; this.tapDistance = 0; this.tapAreaActive = false; }
      }
    }
  }

  updateShapeVelocity() {
    const h = 1 / 4800, out = [0, 0];
    let loX = 0, loY = 0, hiX = 0, hiY = 0;
    for (const sign of [-1, 1]) {
      const sp = copyPose(this.scratchPose, this.pose), v = this.velocity;
      for (const k of ['u', 'v', 'kx', 'ky', 'p', 'acc', 'dx', 'dy']) sp[k] += sign * h * v[k];
      sp.cx = 0; sp.cy = 0;
      this.derivFrame.update(this.reference, sp);
      this.derivFrame.materialToZ(this.graspQx, this.graspQy, out);
      this.derivFrame.zToRendered(out[0], out[1], out);
      if (sign < 0) { loX = out[0]; loY = out[1]; } else { hiX = out[0]; hiY = out[1]; }
    }
    this.shapeVel[0] = (hiX - loX) / (2 * h); this.shapeVel[1] = (hiY - loY) / (2 * h);
  }

  insideRestEnvelope(margin) {
    this.frame.contour(CONTOUR_SAMPLES, this.contour);
    for (let i = 0; i < CONTOUR_SAMPLES; i++) if (this.barSignedDistance(this.contour[i * 2], this.contour[i * 2 + 1]) > -margin) return false;
    return true;
  }

  applyContact() {
    const pose = this.pose, vel = this.velocity, c = this.contour;
    let iterations = 0, worst;
    do {
      this.frame.update(this.reference, pose); this.frame.contour(CONTOUR_SAMPLES, c);
      worst = -Number.MAX_VALUE; let wx = 0, wy = 0;
      for (let i = 0; i < CONTOUR_SAMPLES; i++) {
        const d = this.barSignedDistance(c[i * 2], c[i * 2 + 1]);
        if (d > worst) { worst = d; wx = c[i * 2]; wy = c[i * 2 + 1]; }
      }
      if (worst <= 0) break;
      const e = .5;
      const gx = (this.barSignedDistance(wx + e, wy) - this.barSignedDistance(wx - e, wy)) / (2 * e);
      const gy = (this.barSignedDistance(wx, wy + e) - this.barSignedDistance(wx, wy - e)) / (2 * e);
      const gl = Math.sqrt(gx * gx + gy * gy);
      if (gl < 1e-5) break;
      const nx = gx / gl, ny = gy / gl;
      let opposite = -Number.MAX_VALUE;
      for (let i = 0; i < CONTOUR_SAMPLES; i++) {
        const x = c[i * 2], y = c[i * 2 + 1];
        if ((x - pose.cx) * nx + (y - pose.cy) * ny >= 0) continue;
        opposite = Math.max(opposite, this.barSignedDistance(x, y));
      }
      const bilateral = Math.min(worst, Math.max(opposite, 0)), oneSided = worst - bilateral;
      if (oneSided > 0) { const t = Math.min(oneSided, MAX_CONTACT_STEP); pose.cx -= nx * t; pose.cy -= ny * t; }
      if (bilateral > 0) {
        const spineLength = Math.sqrt(pose.dx * pose.dx + pose.dy * pose.dy), extra = spineLength - this.reference.a;
        if (extra > .5 && Math.abs(nx) > Math.abs(ny)) {
          const take = Math.min(bilateral, extra), sc = Math.max((spineLength - take) / spineLength, .5);
          pose.dx *= sc; pose.dy *= sc; vel.dx *= sc; vel.dy *= sc;
        } else {
          const reach = Math.max(Math.sqrt((wx - pose.cx) ** 2 + (wy - pose.cy) ** 2), 1);
          const shrink = Math.log(Math.max((reach - bilateral) / reach, .5));
          pose.p += Math.max(shrink, -MAX_CONTACT_PRESSURE_STEP);
          if (vel.p > 0) vel.p = 0;
        }
      }
      const vn = vel.cx * nx + vel.cy * ny;
      if (vn > 0) { vel.cx -= vn * nx; vel.cy -= vn * ny; }
      iterations++;
    } while (worst > CONTACT_TOLERANCE && iterations < MAX_CONTACT_ITERATIONS);
    this.frame.update(this.reference, pose); this.frame.contour(CONTOUR_SAMPLES, c);
    worst = -Number.MAX_VALUE;
    for (let i = 0; i < CONTOUR_SAMPLES; i++) worst = Math.max(worst, this.barSignedDistance(c[i * 2], c[i * 2 + 1]));
    if (worst > CONTACT_TOLERANCE) {
      this.contactFailures++; this.solverFailed = true;
      if (![pose.cx, pose.cy, pose.p].every(Number.isFinite)) this.restoreLastGood();
    } else this.solverFailed = false;
    this.frame.update(this.reference, pose);
  }

  barSignedDistance(px, py) {
    const bar = this.bar, hw = bar.width / 2, hh = bar.allowedHalfHeight, rad = Math.min(bar.cornerRadius, hh);
    const qx = Math.abs(px - bar.width / 2) - hw + rad, qy = Math.abs(py - bar.height / 2) - hh + rad;
    const outside = Math.sqrt(Math.max(qx, 0) ** 2 + Math.max(qy, 0) ** 2);
    return Math.min(Math.max(qx, qy), 0) + outside - rad;
  }
  captureLastGood() { copyPose(this.lastGood, this.pose); copyPose(this.lastGoodVelocity, this.velocity); this.hasLastGood = true; }
  restoreLastGood() { if (!this.hasLastGood) return; copyPose(this.pose, this.lastGood); copyPose(this.velocity, this.lastGoodVelocity); }

  admittedSpine() {
    if (!this.itemCentre.length) { this.accommodationDemand = 0; return 0; }
    const g = this.graspX.value, s = this.spec, bar = this.bar, ref = this.reference;
    if (this.accommodationValid && Math.abs(g - this.accommodationGrasp) <= ACCOMMODATION_RESOLVE_PX &&
        Math.abs(this.graspY.value - this.accommodationGraspY) <= ACCOMMODATION_RESOLVE_PX &&
        Math.abs(this.pose.p - this.accommodationPressure) <= ACCOMMODATION_RESOLVE_PRESSURE) return this.accommodationDemand;
    this.accommodationGrasp = g; this.accommodationGraspY = this.graspY.value; this.accommodationPressure = this.pose.p;
    this.accommodationValid = true;
    const d = bar.density;
    let nearest = 0, nearestDistance = Number.MAX_VALUE;
    this.itemCentre.forEach((c, i) => { const dist = Math.abs(c - g); if (dist < nearestDistance) { nearestDistance = dist; nearest = i; } });
    this.admitted = nearest;
    const aperture = ref.a + ref.r * Math.exp(heldPressure(s.heldHeightRatio, bar.height, ref.height));
    const admitInside = aperture - s.admitInsetDp * d, releaseOutside = aperture + s.admitReleaseDp * d;
    let neighbour = -1, neighbourDistance = Number.MAX_VALUE;
    this.itemCentre.forEach((c, i) => {
      if (i === nearest || Math.abs(i - nearest) !== 1) return;
      const dist = Math.abs(c - g), keep = this.admittedNeighbour === i ? dist <= releaseOutside : dist <= admitInside;
      if (keep && dist < neighbourDistance) { neighbourDistance = dist; neighbour = i; }
    });
    this.admittedNeighbour = neighbour;
    const pad = s.admitPaddingDp * d;
    let left = this.itemLeft[nearest] - pad, right = this.itemRight[nearest] + pad;
    if (neighbour >= 0) { left = Math.min(left, this.itemLeft[neighbour] - pad); right = Math.max(right, this.itemRight[neighbour] + pad); }
    const ceiling = s.maxAccommodationSlots * bar.slotWidth;
    let demand = this.bestSpineFor(left, right, ceiling);
    if (demand <= 0 && neighbour >= 0) {
      this.admittedNeighbour = -1;
      demand = this.bestSpineFor(this.itemLeft[nearest] - pad, this.itemRight[nearest] + pad, ceiling);
    }
    this.accommodationDemand = demand; return demand;
  }
  bestSpineFor(left, right, ceiling) {
    if (ceiling <= 0) return 0;
    let bestSpine = 0, bestDeficit = this.coverageDeficit(0, left, right);
    const steps = 16;
    for (let i = 1; i <= steps; i++) {
      const spine = ceiling * i / steps, deficit = this.coverageDeficit(spine, left, right);
      if (deficit < bestDeficit - COVERAGE_EPSILON) { bestDeficit = deficit; bestSpine = spine; }
    }
    if (bestSpine <= 0) return 0;
    let lo = Math.max(bestSpine - ceiling / steps, 0), hi = bestSpine;
    for (let i = 0; i < 8; i++) { const mid = (lo + hi) / 2; if (this.coverageDeficit(mid, left, right) <= bestDeficit + COVERAGE_EPSILON) hi = mid; else lo = mid; }
    return hi;
  }
  coverageDeficit(spineExtra, left, right) {
    const s = this.spec, bar = this.bar, ref = this.reference, probe = copyPose(this.probePose, this.pose), f = this.probeFrame;
    probe.acc = spineExtra; probe.p = Math.max(this.pose.p, heldPressure(s.heldHeightRatio, bar.height, ref.height));
    probe.dx = ref.a; probe.dy = 0; f.update(ref, probe);
    if (this.hasGrasp) {
      const o = [0, 0]; f.materialToRendered(this.graspQx, this.graspQy, o);
      probe.cx = this.graspX.value - (o[0] - probe.cx);
      const cap = Math.max(s.pullFollowCapRatio * bar.height, 1e-4);
      const follow = boundedTravel(s.pullFollow * (this.graspY.value - this.graspY0), cap);
      probe.cy = this.graspY0 + follow - (o[1] - probe.cy); f.update(ref, probe);
    }
    let deficit = 0;
    for (const px of [left, right]) for (const sy of [-1, 1]) {
      const d = f.coverage(px, bar.height / 2 + sy * this.inkHalfHeight);
      if (d > 0) deficit += d;
    }
    return deficit;
  }

  recordQuiet() {
    const p = this.pose, l = this.lastPublished, span = Math.max(this.reference.a + this.reference.r, 1);
    let moved = Math.max(Math.abs(p.cx - l.cx), Math.abs(p.cy - l.cy), Math.abs(p.acc - l.acc), Math.abs(p.dx - l.dx), Math.abs(p.dy - l.dy));
    for (const k of ['p', 'u', 'v', 'kx', 'ky']) moved = Math.max(moved, Math.abs(p[k] - l[k]) * span);
    moved = Math.max(moved, Math.abs(this.form.value - this.formLast) * 100);
    moved = Math.max(moved, Math.abs(this.wallCushion.value - this.wallCushionLast) * 100);
    copyPose(l, p); this.formLast = this.form.value; this.wallCushionLast = this.wallCushion.value;
    this.quietSteps = moved <= QUIET_PX ? this.quietSteps + 1 : 0;
  }

  clampShape() {
    const s = this.spec, p = this.pose, v = this.velocity, r = rho(p);
    if (r > s.maxStrain) { const sc = s.maxStrain / r; p.u *= sc; p.v *= sc; v.u *= sc; v.v *= sc; }
    const taper = Math.sqrt(p.kx * p.kx + p.ky * p.ky);
    if (taper > s.maxTaper) { const sc = s.maxTaper / taper; p.kx *= sc; p.ky *= sc; v.kx *= sc; v.ky *= sc; }
    if (p.acc < 0) { p.acc = 0; v.acc = 0; }
    const maxSpine = this.reference.a + Math.max(s.elongationSlots, s.tapSpineLimitSlots) * Math.max(this.bar.slotWidth, 1);
    const length = Math.sqrt(p.dx * p.dx + p.dy * p.dy);
    if (length > maxSpine && length > 1e-6) { const sc = maxSpine / length; p.dx *= sc; p.dy *= sc; v.dx *= sc; v.dy *= sc; }
  }

  /** How far the contour protrudes past the resting bar, in px. */
  protrusion() {
    this.frame.contour(CONTOUR_SAMPLES, this.contour);
    let worst = 0;
    for (let i = 0; i < CONTOUR_SAMPLES; i++) worst = Math.max(worst, this.barSignedDistance(this.contour[i * 2], this.contour[i * 2 + 1]));
    return worst;
  }
  /** Rendered axis-aligned extents from the sampled contour. */
  extents() {
    this.frame.contour(CONTOUR_SAMPLES, this.contour);
    let left = Infinity, right = -Infinity, top = Infinity, bottom = -Infinity;
    for (let i = 0; i < CONTOUR_SAMPLES; i++) {
      const x = this.contour[i * 2], y = this.contour[i * 2 + 1];
      left = Math.min(left, x); right = Math.max(right, x); top = Math.min(top, y); bottom = Math.max(bottom, y);
    }
    return {left, right, top, bottom, width: right - left, height: bottom - top};
  }
  /** The pose uniforms for a node whose centred frame sits at (originX, originY) in bar px. */
  render(originX = 0, originY = 0) {
    const f = this.frame;
    return {a: [...f.a], aInv: [...f.aInv], c: [f.cx - originX, f.cy - originY, f.bx, f.by],
      d: [f.spine, f.radius, f.scaleX, f.band()],
      // uPoseE: the held lens's superellipse blend (#93), plus wall compression cushion.
      e: [this.squircle, this.squircleExponent, this.wallShare, 0]};
  }
}

function sameBar(a, b) {
  return ['width', 'height', 'inset', 'count', 'cornerRadius', 'baseHalfWidth', 'baseHalfHeight', 'allowedHalfHeight', 'density']
    .every(k => a[k] === b[k]);
}

/**
 * GlassTabBar's gesture protocol over a CalmSelectorController: touch-down aims the selector,
 * a hold or horizontal slop starts a drag, and the end commits the tab the release projects to.
 * Coordinates are bar-local px, times monotonic seconds. Selection is reported, never owned:
 * `onSelect(index)` is called on a tap or committed drag; the host then calls `select`.
 */
/** Compose's FastOutSlowInEasing, cubic-bezier(0.4, 0, 0.2, 1). */
function fastOutSlowIn(u) {
  if (u <= 0 || u >= 1) return clamp(u, 0, 1);
  const bez = (t, p1, p2) => 3 * (1 - t) * (1 - t) * t * p1 + 3 * (1 - t) * t * t * p2 + t * t * t;
  let lo = 0, hi = 1, t = u;
  for (let i = 0; i < 30; i++) { t = (lo + hi) / 2; if (bez(t, .4, .2) < u) lo = t; else hi = t; }
  return bez(t, 0, 1);
}

// #111: a tap that commits to another tab pulses the bar's rim highlight. Compose: Animatable snapped to 1, then
// spring(dampingRatio .34, stiffness 240) to 0 (unit mass); the closed form of that underdamped spring.
const RIM_PULSE_OMEGA = Math.sqrt(240), RIM_PULSE_ZETA = .34;
const RIM_PULSE_DAMPED = RIM_PULSE_OMEGA * Math.sqrt(1 - RIM_PULSE_ZETA * RIM_PULSE_ZETA);
// Past this the envelope is under Compose's 1e-3 visibility gate for good (e^(-zeta*omega*t) * 1.12 < 1e-3).
const RIM_PULSE_SECONDS = 1.4;
/** The tap-commit rim pulse `seconds` after the commit: 1 at the commit, dipping below 0, settling to 0. */
export function rimPulseAt(seconds) {
  if (!(seconds >= 0) || seconds >= RIM_PULSE_SECONDS) return 0;
  const decay = Math.exp(-RIM_PULSE_ZETA * RIM_PULSE_OMEGA * seconds);
  return decay * (Math.cos(RIM_PULSE_DAMPED * seconds) + RIM_PULSE_ZETA * RIM_PULSE_OMEGA / RIM_PULSE_DAMPED * Math.sin(RIM_PULSE_DAMPED * seconds));
}

export function createCalmNavigation({bar, selected = 0, onSelect = () => {}, spec = CALM_SELECTOR_SPEC,
  touchSlop = 8 * bar.density, flingVelocity = 420 * bar.density, motion = true} = {}) {
  const controller = new CalmSelectorController(spec);
  controller.motionEnabled = motion; controller.attach(bar); controller.snapToRest(selected);
  let current = selected, gesture = null, clock = 0, downSelected = selected, pulseFrom = null;
  // GlassTabBarStyle.touchLift: the bar lifts for any touch. As Compose's animateFloatAsState with
  // tween(50) on the press and tween(260) on the lift: FastOutSlowIn, restarting from where it is.
  let touch = {from: 0, to: 0, t0: 0, duration: 1};
  const touchAt = time => {
    const u = clamp((time - touch.t0) / touch.duration, 0, 1);
    return touch.from + (touch.to - touch.from) * fastOutSlowIn(u);
  };
  const touchTo = (to, time) => {
    if (touch.to === to) return;
    touch = {from: touchAt(time), to, t0: time, duration: to > 0 ? .05 : .26};
  };
  const nearest = x => nearestTab(bar, x);
  const firstCentre = () => centreOf(bar, 0), lastCentre = () => centreOf(bar, bar.count - 1);
  function velocity(samples) {
    // Least-squares slope over the last 100 ms, as a stand-in for Compose's VelocityTracker.
    const t1 = samples[samples.length - 1].t, recent = samples.filter(s => t1 - s.t <= .1);
    if (recent.length < 2) return 0;
    const n = recent.length, mt = recent.reduce((a, s) => a + s.t, 0) / n, mx = recent.reduce((a, s) => a + s.x, 0) / n;
    let num = 0, den = 0;
    for (const s of recent) { num += (s.t - mt) * (s.x - mx); den += (s.t - mt) ** 2; }
    return den > 1e-12 ? num / den : 0;
  }
  return {
    controller,
    get selected() { return current; },
    /** The host's selection changed (including in answer to onSelect). */
    select(index) { current = clamp(index, 0, bar.count - 1); if (!gesture) controller.retarget(current); },
    setMotion(enabled) { controller.motionEnabled = enabled; },
    down(x, y, time) {
      const index = nearest(x);
      gesture = {x0: x, y0: y, t0: time, lastIndex: index, dragging: false, samples: [{t: time, x}]};
      downSelected = current;
      if (controller.motionEnabled) touchTo(1, time);
      controller.pointerDown(x, y, time, controller.motionEnabled);
      controller.retarget(index);
    },
    move(x, y, time) {
      if (!gesture) return;
      const g = gesture;
      g.samples.push({t: time, x});
      controller.pointerMove(x, y, time);
      if (!g.dragging) {
        if (!controller.motionEnabled) return;
        // The full hold time, as in GlassTabBar: the selected tab's lens forms sooner, and a scroll may still begin under it.
        const dx = x - g.x0, dy = y - g.y0, held = time - g.t0 >= controller.spec.holdThresholdSeconds;
        const crossed = held ? Math.hypot(dx, dy) > touchSlop : Math.abs(dx) > touchSlop;
        // As GlassTabBar: the drag begins from the down, then the crossing move is applied again,
        // or beginDrag would leave the pointer at the down until the next move.
        if (crossed) { g.dragging = true; controller.beginDrag(g.x0, g.y0); controller.pointerMove(x, y, time); }
        else if (!held && Math.abs(dy) > touchSlop) { this.cancel(time); return; }
        else return;
      }
      g.lastIndex = nearest(clamp(x, firstCentre(), lastCentre()));
    },
    up(x, y, time) {
      if (!gesture) return;
      const g = gesture; gesture = null;
      touchTo(0, time);
      if (!g.dragging) {
        // A tap: the tab under the finger. The host's onSelect owns the selection. A tap that commits to another tab,
        // never a hold, pulses the bar's rim (#111); the bar's style decides whether it shows (touchLift).
        if (g.lastIndex !== downSelected && controller.motionEnabled && !controller.isHeld && !controller.holdFormed && controller.holdLean < .01) pulseFrom = time;
        controller.pointerUp(g.lastIndex); current = g.lastIndex; onSelect(g.lastIndex); return;
      }
      g.samples.push({t: time, x});
      // The lift is the gesture's last sample, as in GlassTabBar.
      controller.pointerMove(x, y, time);
      const v = velocity(g.samples);
      const projected = clamp(v > flingVelocity ? g.lastIndex + 1 : v < -flingVelocity ? g.lastIndex - 1 : g.lastIndex, 0, bar.count - 1);
      controller.pointerUp(projected); current = projected; onSelect(projected);
    },
    /** Another owner took the pointer: settle back to the host's selection, commit nothing. */
    cancel(time) { gesture = null; touchTo(0, time ?? clock); controller.cancel(current); },
    /** Advance to the display time. Returns true while another frame is needed. */
    frame(time) {
      clock = controller.resumedFrameTime(Math.max(clock, time));
      controller.advanceFrameTo(clock);
      // A hold snaps the pulse to 0 (Compose's LaunchedEffect(held)); holds are bit-for-bit untouched.
      if (pulseFrom !== null && (controller.isHeld || clock - pulseFrom >= RIM_PULSE_SECONDS)) pulseFrom = null;
      return !controller.isIdle || !!gesture || clock < touch.t0 + touch.duration || pulseFrom !== null;
    },
    state(originX = 0, originY = 0) {
      const e = controller.extents();
      return {centreX: controller.centreX, centreY: controller.centreY, extents: e,
        formation: controller.formation, transitAppearance: controller.transitAppearance, tapFormed: controller.tapFormed, holdFormed: controller.holdFormed, holdReleasing: controller.holdReleasing, flickLanding: controller.flickLanding,
        holdLook: controller.holdLook, holdRim: controller.holdRim, holdFringe: controller.holdFringe, touch: touchAt(clock),
        rimPulse: pulseFrom === null || controller.isHeld || controller.holdFormed || controller.holdLean >= .01 ? 0 : rimPulseAt(clock - pulseFrom),
        heldTravel: controller.heldTravel, held: controller.isHeld, protrusion: controller.protrusion(),
        // GlassTabBarStyle.itemsFollowBarPress = false: items share the bar's press only as the lens forms.
        itemFollow: (() => { const f = clamp((controller.holdLook - .5) / .5, 0, 1); return f * f * (3 - 2 * f); })(),
        pose: controller.render(originX, originY)};
    },
  };
}
