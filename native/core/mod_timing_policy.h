/* Safe selection of a mod-requested Xbox vblank multiplier.
 *
 * Higher refresh rates alter guest timing, not just presentation. Only enable
 * them when every enabled patch line in the run's manifest was actually
 * installed; otherwise a failed/incompatible FPS patch can make a game run
 * faster without its compensating game-code changes.
 */
#ifndef NATIVE_CORE_MOD_TIMING_POLICY_H
#define NATIVE_CORE_MOD_TIMING_POLICY_H

#include <stdbool.h>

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

/* An unscoped legacy refresh record cannot prove which FPS patch installed.
 * Fail closed rather than allowing unrelated patches to accelerate a title. */
static inline unsigned nc_mod_refresh_multiplier_scoped(unsigned requested_hz, bool has_owner,
                                                          unsigned enabled_patch_lines,
                                                          unsigned applied_patch_lines)
{
    return has_owner ? nc_mod_refresh_multiplier(requested_hz, enabled_patch_lines,
                                                  applied_patch_lines) : 1;
}

#endif
