/*
 * hakuX native core, app front end — presenting the HLE GPU's front image.
 *
 * Once per display refresh the window's thread hands its Android window to
 * the HLE GPU's presenter (hw/xbox/hle/vk/swapchain.h), which draws the
 * front frame into it through a Vulkan swapchain: here, the frame's place in
 * the window (letterboxed to the chosen shape) and the anti-aliasing chosen
 * (nc_present_set_fxaa, nc_present_set_upscale).
 */
#include "native/app/app.h"
#include "native/app/present_aspect.h"
#include "native/dev/dev.h"
#include "hw/xbox/hle/vk/display.h"
#include "hw/xbox/hle/vk/swapchain.h"

#include <pthread.h>
#include <string.h>
#include <sys/system_properties.h>
#include "hw/xbox/hle/prop.h"
#include <time.h>

static int g_aspect = NC_ASPECT_AUTO;
static bool g_widescreen;
static bool g_fxaa;
static int g_upscale = NC_UPSCALE_BILINEAR;
static bool g_profile_lock;
static bool g_shown;

/* Frame rate from the HLE GPU's presented frames. */
static uint64_t g_win_presented, g_win_start_ns, g_last_present_ns, g_seen_presented;
static float g_fps, g_avg_ms, g_last_ms;
/* The presenter thread publishes these values; the Android UI reads them via JNI. */
static pthread_mutex_t g_stats_lock = PTHREAD_MUTEX_INITIALIZER;

/* debug.hakux.present, for comparisons on the device (read every 64
 * refreshes): "fxaa" / "nofxaa", "sgsr" / "bilinear" (the upscaling),
 * "noaverage" (a larger frame sampled bilinearly); otherwise the settings. */
static struct {
    int fxaa, upscale;      /* -1: the setting's */
    bool average;
} g_dbg = {-1, -1, true};

bool nc_present_init(void)
{
    hle_disp_gamma_by_consumer(true); /* before the core starts: frames come without it */
    nc_log("hakuX-app", "present: Vulkan; FXAA %s, upscaling %s", g_fxaa ? "on" : "off",
           g_upscale == NC_UPSCALE_SGSR ? "SGSR" : "bilinear");
    return true;
}

void nc_present_set_fxaa(bool on)
{
    /* Keep the user's base preference; the active profile is applied below. */
    g_fxaa = on;
}

void nc_present_set_upscale(int mode)
{
    g_upscale = mode == NC_UPSCALE_SGSR ? NC_UPSCALE_SGSR : NC_UPSCALE_BILINEAR;
}

void nc_present_set_profile_lock(bool locked)
{
    g_profile_lock = locked;
    /* Clear any debug override cached by a previous game in this process.
     * Base preferences remain intact, so a later normal-profile launch can
     * restore its selected filter without restarting the Android process. */
    g_dbg.fxaa = -1;
    g_dbg.upscale = -1;
    g_dbg.average = true;
    nc_log("hakuX-app", "present: %s for this session%s",
           locked ? "low-load presenter locked" : "normal presenter profile",
           locked ? " (bilinear, no FXAA, averaging enabled)" : "");
}

void nc_present_set_aspect(int mode)
{
    g_aspect = mode;
}

void nc_present_set_widescreen(bool on)
{
    g_widescreen = on;
}

static uint64_t now_ns(void)
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (uint64_t)ts.tv_sec * 1000000000ull + (uint64_t)ts.tv_nsec;
}

static void count_frames(void)
{
    const uint64_t now = now_ns();
    const uint64_t presented = hle_disp_stats().presented;
    if (!g_win_start_ns) {
        g_win_start_ns = now;
        g_win_presented = g_seen_presented = presented;
        return;
    }
    if (presented > g_seen_presented) {
        if (g_last_present_ns) {
            pthread_mutex_lock(&g_stats_lock);
            g_last_ms = (float)(now - g_last_present_ns) / 1e6f / (float)(presented - g_seen_presented);
            pthread_mutex_unlock(&g_stats_lock);
        }
        g_last_present_ns = now;
        g_seen_presented = presented;
    }
    if (now - g_win_start_ns >= 500000000ull) {
        const uint64_t n = presented - g_win_presented;
        const float ms = (float)(now - g_win_start_ns) / 1e6f;
        pthread_mutex_lock(&g_stats_lock);
        g_fps = (float)n * 1000.0f / ms;
        g_avg_ms = n ? ms / (float)n : 0.0f;
        pthread_mutex_unlock(&g_stats_lock);
        g_win_start_ns = now;
        g_win_presented = presented;
    }
}

void nc_present_stats(float *fps, float *avg_ms, float *last_ms)
{
    pthread_mutex_lock(&g_stats_lock);
    *fps = g_fps;
    *avg_ms = g_avg_ms;
    *last_ms = g_last_ms;
    pthread_mutex_unlock(&g_stats_lock);
}

bool nc_present_shown(void)
{
    return __atomic_load_n(&g_shown, __ATOMIC_RELAXED);
}

static void debug_poll(void)
{
    static unsigned n;
    /* Debug properties are useful for A/B testing, but a low-load profile
     * must not change its scaler or filtering while the game is running. */
    if (g_profile_lock || n++ % 64) {
        return;
    }
    char v[PROP_VALUE_MAX] = "";
    hle_prop_get("debug.hakux.present", v);
    g_dbg.fxaa = strstr(v, "nofxaa") ? 0 : strstr(v, "fxaa") ? 1 : -1;
    g_dbg.upscale = strstr(v, "sgsr") ? NC_UPSCALE_SGSR : strstr(v, "bilinear") ? NC_UPSCALE_BILINEAR : -1;
    g_dbg.average = !strstr(v, "noaverage");
}

/* The frame's half size in the window (clip space): letterboxed to the
 * chosen shape, the frame's own (4:3 for 640x480), 4:3, 16:9, or the
 * window's (stretched). */
static void place(uint32_t fw, uint32_t fh, uint32_t ww, uint32_t wh, float *sx, float *sy)
{
    const float wa = (float)ww / (float)wh;
    float fa = (float)fw / (float)fh;
    switch (g_aspect) {
    case NC_ASPECT_4_3:
        fa = 4.0f / 3.0f;
        break;
    case NC_ASPECT_16_9:
        fa = 16.0f / 9.0f;
        break;
    case NC_ASPECT_STRETCH:
        fa = wa;
        break;
    default:
        /* Xbox SD modes can use non-square pixels: a 720x480 (3:2) or
         * 720x576 (5:4) framebuffer is still a 4:3 picture unless widescreen
         * is enabled. The helper also recognizes scaled render targets. */
        fa = nc_present_auto_aspect(fw, fh, g_widescreen);
        break;
    }
    *sx = *sy = 1.0f;
    if (wa > fa) {
        *sx = fa / wa;
    } else {
        *sy = wa / fa;
    }
}

/* With nothing new to show, the refresh goes by: the panel keeps the image,
 * and the loop waits for the next vsync, as acquiring an image paced it. */
static void wait_next_vsync(void)
{
    const uint64_t now = now_ns(), next = nc_dev_nv2a_next_vsync(now);
    const uint64_t until = next ? next + 500000ull : now + 4000000ull;
    const struct timespec ts = {(time_t)(until / 1000000000ull), (long)(until % 1000000000ull)};
    clock_nanosleep(CLOCK_MONOTONIC, TIMER_ABSTIME, &ts, NULL);
}

bool nc_present_frame(struct ANativeWindow *win)
{
    count_frames();
    debug_poll();
    const bool fxaa = g_profile_lock ? false :
        (g_dbg.fxaa < 0 ? g_fxaa : g_dbg.fxaa != 0);
    const int upscale = g_profile_lock ? NC_UPSCALE_BILINEAR :
        (g_dbg.upscale < 0 ? g_upscale : g_dbg.upscale);
    const bool average = g_profile_lock ? true : g_dbg.average;
    /* what places and filters the frame, beside it and the window */
    const uint64_t key = (uint64_t)fxaa | (uint64_t)upscale << 1 | (uint64_t)average << 4 |
                         (uint64_t)g_widescreen << 5 | (uint64_t)(uint32_t)g_aspect << 8;
    if (hle_present_unchanged(win, key)) {
        nc_dev_nv2a_display_pickup(now_ns()); /* it looked: the vblank keeps clear of it */
        wait_next_vsync();
        return true;
    }
    uint32_t ww = 0, wh = 0, fw = 0, fh = 0;
    if (!hle_present_begin(win, &ww, &wh)) {
        return false;
    }
    nc_dev_nv2a_display_pickup(now_ns()); /* the vblank keeps clear of it */
    float sx = 1.0f, sy = 1.0f;
    if (hle_present_frame(&fw, &fh)) {
        place(fw, fh, ww, wh, &sx, &sy);
        __atomic_store_n(&g_shown, true, __ATOMIC_RELAXED);
    }
    hle_present_end(sx, sy, fxaa, upscale, average, key);
    return true;
}
