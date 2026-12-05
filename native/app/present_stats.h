/*
 * hakuX app presenter — stable FPS statistics from successful host presents.
 */
#ifndef NATIVE_APP_PRESENT_STATS_H
#define NATIVE_APP_PRESENT_STATS_H

#include <stdbool.h>
#include <stdint.h>

typedef struct NcPresentStatsState {
    bool initialized;
    uint64_t window_presented;
    uint64_t window_start_ns;
    uint64_t last_present_ns;
    uint64_t seen_presented;
    float fps;
    float avg_ms;
    float last_ms;
} NcPresentStatsState;

/*
 * Count only successful host swapchain presents. The Xbox front-buffer
 * promotion counter is a different clock and may advance more than once
 * between Android window refreshes.
 */
static inline void nc_present_stats_update(NcPresentStatsState *s,
                                           uint64_t now_ns,
                                           uint64_t host_presented)
{
    if (!s->initialized || now_ns < s->window_start_ns ||
        host_presented < s->seen_presented) {
        *s = (NcPresentStatsState){
            .initialized = true,
            .window_presented = host_presented,
            .window_start_ns = now_ns,
            .last_present_ns = now_ns,
            .seen_presented = host_presented,
        };
        return;
    }

    if (host_presented > s->seen_presented) {
        const uint64_t delta = host_presented - s->seen_presented;
        if (now_ns > s->last_present_ns && delta) {
            s->last_ms = (float)((double)(now_ns - s->last_present_ns) /
                                 (double)delta / 1000000.0);
        }
        s->last_present_ns = now_ns;
        s->seen_presented = host_presented;
    }

    const uint64_t elapsed_ns = now_ns - s->window_start_ns;
    if (elapsed_ns >= 500000000ull) {
        const uint64_t frames = host_presented - s->window_presented;
        s->fps = (float)((double)frames * 1000000000.0 / (double)elapsed_ns);
        s->avg_ms = frames
            ? (float)((double)elapsed_ns / (double)frames / 1000000.0)
            : 0.0f;
        s->window_start_ns = now_ns;
        s->window_presented = host_presented;
    }
}

#endif /* NATIVE_APP_PRESENT_STATS_H */
