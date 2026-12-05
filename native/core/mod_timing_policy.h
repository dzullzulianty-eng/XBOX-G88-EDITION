/* Safe selection of a mod-requested Xbox vblank multiplier.
 *
 * Higher refresh rates alter guest timing, not just presentation. Only enable
 * them when every enabled patch line in the run's manifest was actually
 * installed; otherwise a failed/incompatible FPS patch can make a game run
 * faster without its compensating game-code changes.
 */
#ifndef NATIVE_CORE_MOD_TIMING_POLICY_H
#define NATIVE_CORE_MOD_TIMING_POLICY_H

static inline unsigned nc_mod_refresh_multiplier(unsigned requested_hz,
                                                   unsigned enabled_patch_lines,
                                                   unsigned applied_patch_lines)
{
    if (requested_hz != 60 && requested_hz != 120 &&
        requested_hz != 180 && requested_hz != 240) {
        return 1;
    }
    if (requested_hz == 60) {
        return 1;
    }
    if (!enabled_patch_lines || applied_patch_lines != enabled_patch_lines) {
        return 1;
    }
    return requested_hz / 60;
}

#endif
