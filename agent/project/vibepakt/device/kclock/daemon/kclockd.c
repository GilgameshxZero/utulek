/* kclockd: renders the Kompakt screen-off clock and feeds /dev/kclock.
 *
 * Static AArch64 (musl) binary. Shows bold time, date, current weather, the
 * KompaktX notification drawer summary, and up to three upcoming events from
 * flux.md. The kernel module displays the stored 480x800 RGBA frame at panel
 * power-down and redraws it every 5 minutes while the display is off. The
 * buffer is written 180-degree rotated.
 */
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <glob.h>
#include <math.h>
#include <poll.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/inotify.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/timerfd.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>

#include "../kclock_ioctl.h"
#include "applabel.h"
#include "clock_glyphs.h"
#include "weather_icons.h"
#include "sqlite3.h"

#define W KCLOCK_IMG_W
#define H KCLOCK_IMG_H
#define IMG_BYTES KCLOCK_IMG_SIZE
#define LINE_MAX_WIDTH 456
#define WEATHER_WINDOW_SEC (4 * 3600)
#define WEATHER_MAX_SLOTS 64
#define FLUX_MAX_EVENTS 1024
#define FLUX_MAX_LINES 512
#define FLUX_MAX_BYTES (64 * 1024)
#define FLUX_LINE_MAX 1024

#define BATTERY_CAPACITY "/sys/class/power_supply/battery/capacity"
#define WEATHER_PREFS \
    "/data/data/com.mudita.weather/shared_prefs/weather_app_preferences.xml"
#define WEATHER_DB \
    "/data/data/com.mudita.weather/databases/app_database"
#define KOMPAKTX_PREFS \
    "/data/data/com.kompaktx.app/files/datastore/kompaktx_prefs.preferences_pb"
#define KOMPAKTX_DATASTORE \
    "/data/data/com.kompaktx.app/files/datastore"
#define NOTIF_MARKER "/data/misc/kclock_notif_dirty"
#define CPU_POLICY_DIR "/sys/devices/system/cpu/cpufreq/policy0"
#define CPU_IDLE_STATE "/data/adb/modules/kompakt_personalization/cpu_idle.state"
#define CPU_IDLE_DELAY_SEC 60
#define KCLOCK_CONFIG "/data/misc/kclock_config"
#define FLUX_PATH_DEFAULT "/storage/emulated/0/main.syncthing/canon/flux.md"
#define ALERT_SOUND_DEFAULT "/storage/emulated/0/main.syncthing/monochrome/sound/notification-cartoon_wink_magic_sparkle_511483.opus"

#ifndef CLOCK_REALTIME_ALARM
#define CLOCK_REALTIME_ALARM 8
#endif

struct weather_info {
    int have;
    int temp;
    int sev;
};

struct weather_slot {
    long ts;
    int sev;
};

struct flux_event {
    long ts;
    char text[200];
    int dinged;
};

static int32_t fb[W * H] __attribute__((aligned(16)));
static int last_battery = -1;
static struct weather_info weather_cache;
static struct weather_slot weather_slots[WEATHER_MAX_SLOTS];
static int weather_slot_count;
static int weather_fallback_sev = 20;
static long weather_refresh_at;
static int notif_dirty = 1;
static int notif_watch_ok;
static int kx_prefs_valid;
static time_t kx_prefs_mtime;
static off_t kx_prefs_size;
static ino_t kx_prefs_ino;
static struct flux_event flux_events[FLUX_MAX_EVENTS];
static int flux_event_count;
static char flux_cache_path[256];
static time_t flux_cache_mtime;
static off_t flux_cache_size;
static ino_t flux_cache_ino;
static int flux_cache_valid;
static char cur_status[160];
static char cur_events[3][256];
static int cur_nevents;
static char cur_notif[768];
static char cfg_flux_path[512] = FLUX_PATH_DEFAULT;
static int cfg_alert_seconds = 60;
static char cfg_alert_sound[512] = ALERT_SOUND_DEFAULT;
static int cfg_alert_volume = 100;
static int ifd = -1;
static int flux_watch_wd = -1;
static char flux_watch_dir[1024];
static char flux_watch_base[256];
static int config_watch_wd = -1;
static int weather_watch_wd = -1;
static int cpu_applied;

static void blit(const struct kc_glyph *g, int pen_x, int base_y) {
    for (int yy = 0; yy < g->h; yy++) {
        int sy = base_y + g->top + yy;
        if (sy < 0 || sy >= H)
            continue;
        int dy = H - 1 - sy;
        const unsigned char *row = g->mask + (unsigned)yy * g->w;
        for (int xx = 0; xx < g->w; xx++) {
            unsigned char a = row[xx];
            if (!a)
                continue;
            int sx = pen_x + g->left + xx;
            if (sx < 0 || sx >= W)
                continue;
            int dx = W - 1 - sx;
            unsigned v = 255u - a;
            fb[dy * W + dx] = (int32_t)(v | (v << 8) | (v << 16) | 0xff000000u);
        }
    }
}

static long days_from_civil(int y, unsigned m, unsigned d) {
    long era;
    unsigned yoe, doy, doe;

    y -= m <= 2;
    era = (y >= 0 ? y : y - 399) / 400;
    yoe = (unsigned)(y - era * 400);
    doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
    doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    return era * 146097 + (long)doe - 719468;
}

static void epoch_to_utc(long t, int *year, int *mon, int *day,
                         int *hour, int *min) {
    long days = t / 86400;
    long secs = t % 86400;
    if (secs < 0) { secs += 86400; days--; }
    *hour = (int)(secs / 3600);
    *min = (int)((secs % 3600) / 60);

    /* Howard Hinnant's civil_from_days */
    long z = days + 719468;
    long era = (z >= 0 ? z : z - 146096) / 146097;
    unsigned doe = (unsigned)(z - era * 146097);
    unsigned yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
    long y = (long)yoe + era * 400;
    unsigned doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    unsigned mp = (5 * doy + 2) / 153;
    unsigned d = doy - (153 * mp + 2) / 5 + 1;
    unsigned m = mp + (mp < 10 ? 3 : -9);
    y += (m <= 2);
    *year = (int)y;
    *mon = (int)m - 1;
    *day = (int)d;
}

static long epoch_from_utc(int year, int mon, int day, int hour, int min) {
    return days_from_civil(year, (unsigned)(mon + 1), (unsigned)day) * 86400L +
           hour * 3600L + min * 60L;
}

static int read_int_file(const char *path) {
    char buf[32];
    int fd = open(path, O_RDONLY);
    if (fd < 0)
        return -1;
    ssize_t n = read(fd, buf, sizeof(buf) - 1);
    close(fd);
    if (n <= 0)
        return -1;
    buf[n] = 0;
    return atoi(buf);
}

static int read_text_file(const char *path, char *buf, size_t cap) {
    int fd = open(path, O_RDONLY);
    if (fd < 0)
        return -1;
    ssize_t n = read(fd, buf, cap - 1);
    close(fd);
    if (n <= 0)
        return -1;
    buf[n] = 0;
    while (n > 0 && (buf[n - 1] == '\n' || buf[n - 1] == '\r' ||
                     buf[n - 1] == ' '))
        buf[--n] = 0;
    return 0;
}

static int write_text_file(const char *path, const char *value) {
    int fd = open(path, O_WRONLY | O_CLOEXEC);
    if (fd < 0)
        return -1;
    size_t len = strlen(value);
    ssize_t n = write(fd, value, len);
    close(fd);
    return n == (ssize_t)len ? 0 : -1;
}

static void trim_line(char *s) {
    size_t n = strlen(s);
    while (n > 0 && (s[n - 1] == '\n' || s[n - 1] == '\r' || s[n - 1] == ' '))
        s[--n] = 0;
}

static void cpu_apply_min(void) {
    char orig_gov[64], orig_min[32], orig_max[32], min_target[32];
    memset(orig_gov, 0, sizeof(orig_gov));
    memset(orig_min, 0, sizeof(orig_min));
    memset(orig_max, 0, sizeof(orig_max));
    memset(min_target, 0, sizeof(min_target));
    if (access(CPU_IDLE_STATE, F_OK) != 0) {
        if (read_text_file(CPU_POLICY_DIR "/scaling_governor", orig_gov, sizeof(orig_gov)) != 0)
            snprintf(orig_gov, sizeof(orig_gov), "schedutil");
        if (read_text_file(CPU_POLICY_DIR "/scaling_min_freq", orig_min, sizeof(orig_min)) != 0)
            snprintf(orig_min, sizeof(orig_min), "850000");
        if (read_text_file(CPU_POLICY_DIR "/scaling_max_freq", orig_max, sizeof(orig_max)) != 0)
            snprintf(orig_max, sizeof(orig_max), "2001000");
        if (read_text_file("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_min_freq",
                           min_target, sizeof(min_target)) != 0)
            snprintf(min_target, sizeof(min_target), "%s", orig_min);
        FILE *f = fopen(CPU_IDLE_STATE, "w");
        if (f) {
            fprintf(f, "%s\n%s\n%s\n%s\n", orig_gov, orig_min, orig_max, min_target);
            fclose(f);
        }
    } else {
        FILE *f = fopen(CPU_IDLE_STATE, "r");
        if (!f)
            return;
        if (!fgets(orig_gov, sizeof(orig_gov), f)) orig_gov[0] = 0;
        if (!fgets(orig_min, sizeof(orig_min), f)) orig_min[0] = 0;
        if (!fgets(orig_max, sizeof(orig_max), f)) orig_max[0] = 0;
        if (!fgets(min_target, sizeof(min_target), f)) min_target[0] = 0;
        fclose(f);
        trim_line(orig_gov);
        trim_line(orig_min);
        trim_line(orig_max);
        trim_line(min_target);
        if (!min_target[0])
            snprintf(min_target, sizeof(min_target), "%s", orig_min);
    }
    if (!min_target[0])
        return;
    write_text_file(CPU_POLICY_DIR "/scaling_min_freq", min_target);
    write_text_file(CPU_POLICY_DIR "/scaling_max_freq", min_target);
    write_text_file(CPU_POLICY_DIR "/scaling_governor", "powersave");
    cpu_applied = 1;
    fprintf(stderr, "kclockd: cpu idle applied min=%s\n", min_target);
}

static void cpu_restore(void) {
    char orig_gov[64] = "", orig_min[32] = "", orig_max[32] = "", min_target[32] = "";
    FILE *f = fopen(CPU_IDLE_STATE, "r");
    if (f) {
        if (!fgets(orig_gov, sizeof(orig_gov), f)) orig_gov[0] = 0;
        if (!fgets(orig_min, sizeof(orig_min), f)) orig_min[0] = 0;
        if (!fgets(orig_max, sizeof(orig_max), f)) orig_max[0] = 0;
        if (!fgets(min_target, sizeof(min_target), f)) min_target[0] = 0;
        fclose(f);
        trim_line(orig_gov);
        trim_line(orig_min);
        trim_line(orig_max);
        if (orig_max[0])
            write_text_file(CPU_POLICY_DIR "/scaling_max_freq", orig_max);
        if (orig_min[0])
            write_text_file(CPU_POLICY_DIR "/scaling_min_freq", orig_min);
        if (orig_gov[0])
            write_text_file(CPU_POLICY_DIR "/scaling_governor", orig_gov);
        unlink(CPU_IDLE_STATE);
    }
    cpu_applied = 0;
    fprintf(stderr, "kclockd: cpu idle restored\n");
}

static int charger_connected(void) {
    static const char *paths[] = {
        "/sys/class/power_supply/mt6370_pmu_charger/online",
        "/sys/class/power_supply/mtk-master-charger/online",
        "/sys/class/power_supply/usb/online",
        "/sys/class/power_supply/ac/online",
    };
    char st[32];

    for (size_t i = 0; i < sizeof(paths) / sizeof(paths[0]); i++) {
        int v = read_int_file(paths[i]);
        if (v >= 0)
            return v == 1;
    }
    if (read_text_file("/sys/class/power_supply/battery/status", st, sizeof(st)) == 0 &&
        strcmp(st, "Discharging") != 0 && strcmp(st, "Unknown") != 0)
        return 1;
    return 0;
}

static void set_pixel(int x, int y, int black) {
    if (x < 0 || x >= W || y < 0 || y >= H)
        return;
    int dx = W - 1 - x;
    int dy = H - 1 - y;
    fb[dy * W + dx] = black ? (int32_t)0xff000000 : (int32_t)0xffffffff;
}

static void fill_rect(int x, int y, int w, int h, int black) {
    for (int yy = 0; yy < h; yy++)
        for (int xx = 0; xx < w; xx++)
            set_pixel(x + xx, y + yy, black);
}

static void draw_line_thick(int x0, int y0, int x1, int y1, int thick) {
    int dx = abs(x1 - x0), sx = x0 < x1 ? 1 : -1;
    int dy = -abs(y1 - y0), sy = y0 < y1 ? 1 : -1;
    int err = dx + dy;

    for (;;) {
        fill_rect(x0 - thick / 2, y0 - thick / 2, thick, thick, 1);
        if (x0 == x1 && y0 == y1)
            break;
        int e2 = 2 * err;
        if (e2 >= dy) {
            err += dy;
            x0 += sx;
        }
        if (e2 <= dx) {
            err += dx;
            y0 += sy;
        }
    }
}

static void draw_bitmap(const char *const *rows, int w, int h, int x, int y) {
    for (int yy = 0; yy < h; yy++)
        for (int xx = 0; xx < w; xx++)
            if (rows[yy][xx] == '#')
                set_pixel(x + xx, y + yy, 1);
}

#define ICON_SCALE 1.8f

static int iscale(int v) {
    return (int)lroundf(v * ICON_SCALE);
}

static void icon_rect(int x, int y, int lx, int ly, int lw, int lh, int black) {
    int px0 = x + iscale(lx);
    int py0 = y + iscale(ly);
    int px1 = x + iscale(lx + lw);
    int py1 = y + iscale(ly + lh);
    fill_rect(px0, py0, px1 - px0 > 0 ? px1 - px0 : 1,
              py1 - py0 > 0 ? py1 - py0 : 1, black);
}

static void icon_line(int x, int y, int x0, int y0, int x1, int y1, int thick) {
    draw_line_thick(x + iscale(x0), y + iscale(y0),
                    x + iscale(x1), y + iscale(y1), iscale(thick));
}

static void draw_battery_icon(int x, int y) {
    icon_rect(x, y, 0, 0, 18, 12, 1);
    icon_rect(x, y, 2, 2, 14, 8, 0);
    icon_rect(x, y, 18, 3, 3, 6, 1);
}

static void draw_plug_icon(int x, int y) {
    icon_rect(x, y, 2, 0, 4, 7, 1);
    icon_rect(x, y, 13, 0, 4, 7, 1);
    icon_rect(x, y, 0, 6, 19, 7, 1);
    icon_rect(x, y, 8, 13, 3, 4, 1);
    icon_rect(x, y, 9, 17, 2, 3, 1);
}

static void draw_weather_icon(int x, int y, int sev) {
    switch (sev) {
    case 10:
        draw_bitmap(kc_ic_sun, 43, 43, x, y);
        return;
    case 30:
        icon_rect(x, y, 3, 7, 18, 3, 1);
        icon_rect(x, y, 5, 12, 15, 3, 1);
        icon_rect(x, y, 2, 17, 14, 3, 1);
        return;
    case 40:
        icon_line(x, y, 3, 7, 19, 7, 2);
        icon_line(x, y, 19, 7, 21, 9, 2);
        icon_line(x, y, 21, 9, 21, 11, 2);
        icon_line(x, y, 5, 12, 16, 12, 2);
        icon_line(x, y, 16, 12, 18, 14, 2);
        icon_line(x, y, 18, 14, 18, 16, 2);
        icon_line(x, y, 3, 17, 13, 17, 2);
        return;
    case 50:
        draw_bitmap(kc_ic_rain, 43, 43, x, y);
        return;
    case 60:
        draw_bitmap(kc_ic_snow, 43, 43, x, y);
        return;
    case 70:
        draw_bitmap(kc_ic_thunder, 43, 43, x, y);
        return;
    default:
        draw_bitmap(kc_ic_cloud, 43, 43, x, y);
        return;
    }
}

static int read_default_location(double *lat, double *lon) {
    char buf[4096];
    int fd = open(WEATHER_PREFS, O_RDONLY);
    if (fd < 0)
        return 0;
    ssize_t n = read(fd, buf, sizeof(buf) - 1);
    close(fd);
    if (n <= 0)
        return 0;
    buf[n] = 0;

    const char *p = strstr(buf, "lat&quot;:");
    if (!p)
        p = strstr(buf, "\"lat\":");
    if (!p)
        return 0;
    p = strchr(p, ':');
    if (!p)
        return 0;
    char *end;
    double a = strtod(p + 1, &end);
    if (end == p + 1)
        return 0;

    const char *q = strstr(end, "lon&quot;:");
    if (!q)
        q = strstr(end, "\"lon\":");
    if (!q)
        return 0;
    q = strchr(q, ':');
    if (!q)
        return 0;
    double b = strtod(q + 1, &end);
    if (end == q + 1)
        return 0;

    *lat = a;
    *lon = b;
    return 1;
}

static int weather_severity(const char *main, const char *desc) {
    char both[128];
    snprintf(both, sizeof(both), "%s %s", main ? main : "", desc ? desc : "");
    for (char *p = both; *p; p++) {
        if (*p >= 'A' && *p <= 'Z')
            *p = (char)(*p - 'A' + 'a');
    }
    if (strstr(both, "thunder") || strstr(both, "tornado"))
        return 70;
    if (strstr(both, "snow") || strstr(both, "sleet") || strstr(both, "freezing"))
        return 60;
    if (strstr(both, "rain") || strstr(both, "drizzle") || strstr(both, "shower"))
        return 50;
    if (strstr(both, "squall") || strstr(both, "wind"))
        return 40;
    if (strstr(both, "mist") || strstr(both, "fog") || strstr(both, "haze") ||
        strstr(both, "smoke") || strstr(both, "dust") || strstr(both, "sand") ||
        strstr(both, "ash"))
        return 30;
    if (strstr(both, "cloud") || strstr(both, "overcast"))
        return 20;
    if (strstr(both, "clear") || strstr(both, "sun"))
        return 10;
    return 20;
}

static void copy_json_string(const char *p, char *out, size_t cap) {
    size_t o = 0;
    if (*p != '"') { out[0] = 0; return; }
    p++;
    while (*p && *p != '"' && o + 1 < cap) {
        if (*p == '\\' && p[1])
            p++;
        out[o++] = *p++;
    }
    out[o] = 0;
}

static void load_hourly_slots(const char *json, long now, long sync_sec,
                              double *first_c) {
    const char *p = json;
    int have_shift = 0, have_first = 0;
    long shift = 0;

    weather_slot_count = 0;
    while (p && *p) {
        const char *a = strstr(p, "{\"a\":");
        const char *q, *bobj, *bend, *m, *d, *ts;
        double t;
        int y, mo, da, hh, mm, ss, tsev;
        long ets;
        char main_s[64], desc_s[128];

        if (!a)
            break;
        q = a + 5;
        t = strtod(q, (char **)&q);
        if (q == a + 5)
            break;
        bobj = strstr(q, "\"b\":{");
        if (!bobj)
            break;
        bend = strstr(bobj, "},\"c\":\"");
        if (!bend)
            break;
        m = strstr(bobj, "\"b\":\"");
        if (!m || m > bend) {
            p = bend + 1;
            continue;
        }
        copy_json_string(m + 4, main_s, sizeof(main_s));
        d = strstr(m, ",\"c\":\"");
        if (d && d < bend)
            copy_json_string(d + 5, desc_s, sizeof(desc_s));
        else
            desc_s[0] = 0;

        ts = bend + 7;
        if (sscanf(ts, "%d-%d-%d %02d:%02d:%02d", &y, &mo, &da, &hh, &mm, &ss) == 6) {
            ets = epoch_from_utc(y, mo - 1, da, hh, mm);
            /* OpenWeather dt_txt is formatted in the forecast city's local
             * time, while sync time is UTC. The first hourly slot is the next
             * local hour after the sync; use that to recover the offset. */
            if (!have_shift) {
                long actual_first = ((sync_sec / 3600) + 1) * 3600;
                shift = actual_first - ets;
                have_shift = 1;
            }
            ets += shift;
            if (ets + 3600 > now && weather_slot_count < WEATHER_MAX_SLOTS) {
                if (!have_first) {
                    *first_c = t - 273.15;
                    have_first = 1;
                }
                tsev = weather_severity(main_s, desc_s);
                weather_slots[weather_slot_count].ts = ets;
                weather_slots[weather_slot_count].sev = tsev;
                weather_slot_count++;
            }
        }
        p = ts;
        p = strchr(p, '"');
        if (p) p++;
    }
}

static int weather_window_sev(long now) {
    int sev = 0;
    long end_window = now + WEATHER_WINDOW_SEC;
    for (int i = 0; i < weather_slot_count; i++) {
        if (weather_slots[i].ts + 3600 > now && weather_slots[i].ts <= end_window &&
            weather_slots[i].sev > sev)
            sev = weather_slots[i].sev;
    }
    return sev;
}

static sqlite3_stmt *prepare_loc_or_latest(sqlite3 *db, const char *loc_sql,
                                             const char *latest_sql, int have_loc,
                                             double lat, double lon) {
    sqlite3_stmt *st = NULL;

    if (have_loc) {
        if (sqlite3_prepare_v2(db, loc_sql, -1, &st, NULL) == SQLITE_OK) {
            sqlite3_bind_double(st, 1, lat);
            sqlite3_bind_double(st, 2, lon);
            return st;
        }
        sqlite3_finalize(st);
        st = NULL;
    }
    if (!latest_sql || sqlite3_prepare_v2(db, latest_sql, -1, &st, NULL) != SQLITE_OK) {
        sqlite3_finalize(st);
        return NULL;
    }
    return st;
}

static int read_weather(struct weather_info *out) {
    static sqlite3 *db;
    sqlite3_stmt *st = NULL;
    double lat = 0, lon = 0;
    int have_loc, got = 0;
    struct weather_info wi;
    int have_temp = 0;
    double cur_k = 0, hourly_first = 0;
    int have_sev = 0;
    char main_s[64] = "", desc_s[128] = "";

    memset(&wi, 0, sizeof(wi));
    if (!db) {
        if (sqlite3_open_v2(WEATHER_DB, &db, SQLITE_OPEN_READONLY, NULL) != SQLITE_OK) {
            if (db)
                sqlite3_close(db);
            db = NULL;
            return 0;
        }
        sqlite3_busy_timeout(db, 500);
    }
    have_loc = read_default_location(&lat, &lon);

    /* Current temperature + main/description (fallback label). */
    st = prepare_loc_or_latest(db,
        "SELECT temperature, main, description FROM weather"
        " WHERE abs(lat-?1)<0.0001 AND abs(lon-?2)<0.0001"
        " ORDER BY lastSyncedTimestamp DESC LIMIT 1",
        "SELECT temperature, main, description FROM weather"
        " ORDER BY lastSyncedTimestamp DESC LIMIT 1",
        have_loc, lat, lon);
    if (st && sqlite3_step(st) == SQLITE_ROW) {
        cur_k = sqlite3_column_double(st, 0);
        const unsigned char *m = sqlite3_column_text(st, 1);
        const unsigned char *d = sqlite3_column_text(st, 2);
        if (m) snprintf(main_s, sizeof(main_s), "%s", (const char *)m);
        if (d) snprintf(desc_s, sizeof(desc_s), "%s", (const char *)d);
        have_temp = 1;
    }
    sqlite3_finalize(st);
    st = NULL;

    /* Condition label from the next four hours of hourly forecast. */
    if (have_loc) {
        st = prepare_loc_or_latest(db,
            "SELECT lastSyncedTimestamp, hourlyWeatherList FROM hourlyWeather"
            " WHERE abs(lat-?1)<0.0001 AND abs(lon-?2)<0.0001"
            " ORDER BY lastSyncedTimestamp DESC LIMIT 1",
            NULL, 1, lat, lon);
        if (st && sqlite3_step(st) == SQLITE_ROW) {
            long sync_sec = (long)(sqlite3_column_int64(st, 0) / 1000);
            const unsigned char *txt = sqlite3_column_text(st, 1);
            if (txt) {
                struct timespec ts;
                clock_gettime(CLOCK_REALTIME, &ts);
                load_hourly_slots((const char *)txt, ts.tv_sec, sync_sec,
                                  &hourly_first);
                have_sev = 1;
            }
        }
        sqlite3_finalize(st);
        st = NULL;
    }

    weather_fallback_sev = (main_s[0] || desc_s[0])
        ? weather_severity(main_s, desc_s) : 20;
    if (!weather_fallback_sev)
        weather_fallback_sev = 20;
    {
        struct timespec ts;
        clock_gettime(CLOCK_REALTIME, &ts);
        wi.sev = weather_window_sev(ts.tv_sec);
    }
    if (!wi.sev)
        wi.sev = weather_fallback_sev;

    if (have_temp) {
        double c = cur_k - 273.15;
        wi.temp = (int)(c >= 0 ? c + 0.5 : c - 0.5);
        wi.have = 1;
        got = 1;
    } else if (have_sev) {
        wi.temp = (int)(hourly_first >= 0 ? hourly_first + 0.5 : hourly_first - 0.5);
        wi.have = 1;
        got = 1;
    }

    if (got) {
        *out = wi;
        return 1;
    }
    return 0;
}

static void trim_eol(char *s) {
    size_t n = strlen(s);
    while (n > 0 && (s[n - 1] == '\n' || s[n - 1] == '\r' ||
                     s[n - 1] == ' ' || s[n - 1] == '\t'))
        s[--n] = 0;
    char *p = s;
    while (*p == ' ' || *p == '\t')
        p++;
    if (p != s)
        memmove(s, p, strlen(p) + 1);
}

static void load_kclock_config(void) {
    char buf[2048];
    int fd = open(KCLOCK_CONFIG, O_RDONLY | O_CLOEXEC);
    if (fd < 0)
        return;
    ssize_t n = read(fd, buf, sizeof(buf) - 1);
    close(fd);
    if (n <= 0)
        return;
    buf[n] = 0;
    char *p = buf;
    while (p && *p) {
        char *line = p;
        char *nl = strchr(p, '\n');
        if (nl) {
            *nl = 0;
            p = nl + 1;
        } else {
            p = NULL;
        }
        trim_eol(line);
        if (!line[0] || line[0] == '#')
            continue;
        char *eq = strchr(line, '=');
        if (!eq)
            continue;
        *eq = 0;
        char *key = line;
        char *val = eq + 1;
        trim_eol(key);
        while (*val == ' ' || *val == '\t')
            val++;
        char *end = val + strlen(val);
        while (end > val && (end[-1] == ' ' || end[-1] == '\t'))
            *--end = 0;
        if (strcmp(key, "flux_path") == 0 && val[0])
            snprintf(cfg_flux_path, sizeof(cfg_flux_path), "%s", val);
        else if (strcmp(key, "alert_time_seconds") == 0) {
            char *ep = NULL;
            long v = strtol(val, &ep, 10);
            if (ep != val && v >= 0 && v <= 86400)
                cfg_alert_seconds = (int)v;
        } else if (strcmp(key, "alert_sound") == 0 && val[0])
            snprintf(cfg_alert_sound, sizeof(cfg_alert_sound), "%s", val);
        else if (strcmp(key, "alert_volume") == 0) {
            char *ep = NULL;
            long v = strtol(val, &ep, 10);
            if (ep != val && v >= 0 && v <= 100)
                cfg_alert_volume = (int)v;
        }
    }
}

static int try_path_candidate(const char *cand, char *out, size_t cap) {
    struct stat st;
    if (stat(cand, &st) == 0 && S_ISREG(st.st_mode)) {
        snprintf(out, cap, "%s", cand);
        return 1;
    }
    return 0;
}

static int try_glob_candidate(const char *cand, char *out, size_t cap) {
    if (!strpbrk(cand, "*?["))
        return try_path_candidate(cand, out, cap);
    glob_t g;
    memset(&g, 0, sizeof(g));
    int rc = glob(cand, 0, NULL, &g);
    int ok = 0;
    if (rc == 0) {
        for (size_t i = 0; i < g.gl_pathc; i++) {
            if (try_path_candidate(g.gl_pathv[i], out, cap)) {
                ok = 1;
                break;
            }
        }
    }
    globfree(&g);
    return ok;
}

static int resolve_configured_path(const char *cfg, const char *fallback_rel,
                                   int use_glob, char *out, size_t cap) {
    char cand[1024];
    const char *value = (cfg && cfg[0]) ? cfg : fallback_rel;
    if (!value || !value[0])
        return 0;
    if (value[0] == '/') {
        if (strncmp(value, "/storage/emulated/0/", 20) == 0) {
            snprintf(cand, sizeof(cand), "%s", value);
            if ((use_glob ? try_glob_candidate(cand, out, cap) : try_path_candidate(cand, out, cap)))
                return 1;
            snprintf(cand, sizeof(cand), "/data/media/0/%s", value + 20);
            return use_glob ? try_glob_candidate(cand, out, cap)
                            : try_path_candidate(cand, out, cap);
        }
        if (strncmp(value, "/data/media/0/", 14) == 0) {
            snprintf(cand, sizeof(cand), "/storage/emulated/0/%s", value + 14);
            if ((use_glob ? try_glob_candidate(cand, out, cap) : try_path_candidate(cand, out, cap)))
                return 1;
            snprintf(cand, sizeof(cand), "%s", value);
            return use_glob ? try_glob_candidate(cand, out, cap)
                            : try_path_candidate(cand, out, cap);
        }
        return use_glob ? try_glob_candidate(value, out, cap)
                        : try_path_candidate(value, out, cap);
    }
    static const char *const prefixes[] = {
        "/storage/emulated/0/main.syncthing/",
        "/data/media/0/main.syncthing/",
        "/storage/emulated/0/",
        "/data/media/0/",
    };
    for (size_t i = 0; i < sizeof(prefixes) / sizeof(prefixes[0]); i++) {
        snprintf(cand, sizeof(cand), "%s%s", prefixes[i], value);
        if (use_glob ? try_glob_candidate(cand, out, cap)
                     : try_path_candidate(cand, out, cap))
            return 1;
    }
    return 0;
}

static int resolve_flux_path(char *out, size_t cap) {
    return resolve_configured_path(cfg_flux_path, FLUX_PATH_DEFAULT, 0, out, cap);
}

static int resolve_sound_path(char *out, size_t cap) {
    return resolve_configured_path(cfg_alert_sound, ALERT_SOUND_DEFAULT, 1, out, cap);
}

static void play_alert(void) {
    char path[1024];
    if (!resolve_sound_path(path, sizeof(path))) {
        fprintf(stderr, "kclockd: alert sound not found: %s\n", cfg_alert_sound);
        return;
    }
    fprintf(stderr, "kclockd: alert %s\n", path);
    char volbuf[16];
    snprintf(volbuf, sizeof(volbuf), "%d", cfg_alert_volume);
    pid_t pid = fork();
    if (pid == 0) {
        int dn = open("/dev/null", O_RDWR);
        if (dn >= 0) {
            dup2(dn, STDIN_FILENO);
            dup2(dn, STDOUT_FILENO);
            dup2(dn, STDERR_FILENO);
            close(dn);
        }
        execl("/system/bin/am", "am", "broadcast", "--user", "0", "-n",
              "gr.nikolasspyr.integritycheck/com.gilgamesh.vibepakt.DingReceiver",
              "-a", "com.gilgamesh.vibepakt.DING", "--es", "path", path,
              "--ei", "volume", volbuf, (char *)NULL);
        _exit(127);
    }
    if (pid > 0)
        waitpid(pid, NULL, 0);
}

static void check_flux_alerts(long now) {
    int window = cfg_alert_seconds;
    if (window < 0)
        window = 0;
    for (int i = 0; i < flux_event_count; i++) {
        struct flux_event *ev = &flux_events[i];
        if (ev->dinged)
            continue;
        if (ev->ts < now) {
            ev->dinged = 1;
            continue;
        }
        if (ev->ts - now <= window) {
            ev->dinged = 1;
            play_alert();
        }
    }
}

static long next_alert_time(long now) {
    int window = cfg_alert_seconds;
    if (window < 0)
        window = 0;
    long best = 0;
    for (int i = 0; i < flux_event_count; i++) {
        const struct flux_event *ev = &flux_events[i];
        if (ev->dinged || ev->ts < now)
            continue;
        long at = ev->ts - window;
        if (at < now)
            at = now;
        if (!best || at < best)
            best = at;
    }
    return best;
}

static void configured_flux_candidate(char *out, size_t cap) {
    if (cfg_flux_path[0] == '/')
        snprintf(out, cap, "%s", cfg_flux_path);
    else
        snprintf(out, cap, "/storage/emulated/0/main.syncthing/%s", cfg_flux_path);
}

static int update_flux_watch(void) {
    if (ifd < 0)
        return 0;
    char path[1024], dir[1024];
    char base[256];
    configured_flux_candidate(path, sizeof(path));
    char *slash = strrchr(path, '/');
    if (!slash || slash == path)
        return 0;
    size_t dlen = (size_t)(slash - path);
    if (dlen >= sizeof(dir))
        dlen = sizeof(dir) - 1;
    memcpy(dir, path, dlen);
    dir[dlen] = 0;
    snprintf(base, sizeof(base), "%s", slash + 1);
    if (flux_watch_wd >= 0 && strcmp(dir, flux_watch_dir) == 0 &&
        strcmp(base, flux_watch_base) == 0)
        return 0;
    if (flux_watch_wd >= 0)
        inotify_rm_watch(ifd, flux_watch_wd);
    flux_watch_wd = inotify_add_watch(ifd, dir,
        IN_MODIFY | IN_CLOSE_WRITE | IN_ATTRIB | IN_MOVED_TO |
        IN_MOVED_FROM | IN_CREATE | IN_DELETE);
    snprintf(flux_watch_dir, sizeof(flux_watch_dir), "%s", dir);
    snprintf(flux_watch_base, sizeof(flux_watch_base), "%s", base);
    return 1;
}

static int flux_digits(const char *p, const char *end, int count, int *out) {
    int v = 0;
    if (end - p < count)
        return 0;
    for (int i = 0; i < count; i++) {
        if (p[i] < '0' || p[i] > '9')
            return 0;
        v = v * 10 + (p[i] - '0');
    }
    *out = v;
    return 1;
}

static int flux_var_digits(const char *p, const char *end, int *out) {
    int v = 0, n = 0;
    while (p < end && *p >= '0' && *p <= '9' && n < 4) {
        v = v * 10 + (*p - '0');
        p++;
        n++;
    }
    if (!n)
        return 0;
    *out = v;
    return 1;
}

static int flux_event_cmp(const void *a, const void *b) {
    const struct flux_event *x = a, *y = b;
    if (x->ts != y->ts)
        return x->ts < y->ts ? -1 : 1;
    return strcmp(x->text, y->text);
}

static int date_before(int y, int m, int d, int ty, int tm, int td) {
    if (y != ty) return y < ty;
    if (m != tm) return m < tm;
    return d < td;
}

static void parse_flux_file(const char *path, long now) {
    FILE *f;
    char line[FLUX_LINE_MAX];
    int cur_y = -1, cur_m = -1, cur_d = -1;
    int today_y, today_m, today_d, hour, min;
    int lines = 0;
    size_t bytes = 0;

    long old_ding_ts[64];
    char old_ding_text[64][200];
    int old_ding_n = 0;
    for (int i = 0; i < flux_event_count && old_ding_n < 64; i++) {
        if (flux_events[i].dinged) {
            old_ding_ts[old_ding_n] = flux_events[i].ts;
            snprintf(old_ding_text[old_ding_n], sizeof(old_ding_text[old_ding_n]),
                     "%s", flux_events[i].text);
            old_ding_n++;
        }
    }
    flux_event_count = 0;
    epoch_to_utc(now, &today_y, &today_m, &today_d, &hour, &min);
    f = fopen(path, "r");
    if (!f)
        return;

    while (lines < FLUX_MAX_LINES && bytes < FLUX_MAX_BYTES &&
           fgets(line, sizeof(line), f)) {
        size_t line_len = strlen(line);
        char *p = line;
        char *e;

        lines++;
        bytes += line_len;
        while (line_len && (line[line_len - 1] == '\n' || line[line_len - 1] == '\r'))
            line[--line_len] = 0;
        e = line + line_len;

        if (line_len >= 3 && memcmp(p, "## ", 3) == 0) {
            int y;
            if (flux_digits(p + 3, e, 4, &y) &&
                (line_len == 7 || e[4] < '0' || e[4] > '9')) {
                cur_y = y;
                cur_m = cur_d = -1;
                if (cur_y < today_y)
                    break;
            } else {
                cur_y = cur_m = cur_d = -1;
            }
        } else if (line_len >= 4 && memcmp(p, "### ", 4) == 0) {
            int m;
            if (cur_y >= 0 && flux_var_digits(p + 4, e, &m)) {
                cur_m = m - 1;
                cur_d = -1;
                if (cur_y < today_y || (cur_y == today_y && cur_m < today_m))
                    break;
            }
        } else if (line_len >= 5 && memcmp(p, "#### ", 5) == 0) {
            int d;
            if (cur_y >= 0 && cur_m >= 0 && flux_var_digits(p + 5, e, &d)) {
                cur_d = d;
                if (date_before(cur_y, cur_m, cur_d, today_y, today_m, today_d))
                    break;
            }
        } else if (cur_y >= 0 && cur_m >= 0 && cur_d >= 0 &&
                   line_len >= 5 && p[4] == ' ' &&
                   p[0] >= '0' && p[0] <= '9' && p[1] >= '0' && p[1] <= '9' &&
                   p[2] >= '0' && p[2] <= '9' && p[3] >= '0' && p[3] <= '9') {
            int hh = (p[0] - '0') * 10 + (p[1] - '0');
            int mm = (p[2] - '0') * 10 + (p[3] - '0');
            if (hh <= 23 && mm <= 59 && flux_event_count < FLUX_MAX_EVENTS) {
                struct flux_event *ev = &flux_events[flux_event_count++];
                size_t tlen = line_len - 5;
                if (tlen >= sizeof(ev->text))
                    tlen = sizeof(ev->text) - 1;
                memcpy(ev->text, p + 5, tlen);
                ev->text[tlen] = 0;
                while (tlen > 0 && (ev->text[tlen - 1] == ' ' || ev->text[tlen - 1] == '\t'))
                    ev->text[--tlen] = 0;
                ev->ts = epoch_from_utc(cur_y, cur_m, cur_d, hh, mm);
                ev->dinged = 0;
            }
        }
    }
    fclose(f);
    fprintf(stderr, "kclockd: flux events=%d\n", flux_event_count);
    for (int i = 0; i < flux_event_count; i++) {
        for (int j = 0; j < old_ding_n; j++) {
            if (flux_events[i].ts == old_ding_ts[j] &&
                strcmp(flux_events[i].text, old_ding_text[j]) == 0) {
                flux_events[i].dinged = 1;
                break;
            }
        }
    }
    if (flux_event_count > 1)
        qsort(flux_events, (size_t)flux_event_count, sizeof(flux_events[0]), flux_event_cmp);
}

static void find_next_events(long now, char lines[3][256], int max_lines, int *count_out) {
    char pathbuf[1024];
    const char *path = NULL;
    struct stat st;
    int n = 0;

    if (resolve_flux_path(pathbuf, sizeof(pathbuf)) && stat(pathbuf, &st) == 0)
        path = pathbuf;
    if (!path) {
        flux_cache_valid = 0;
        flux_event_count = 0;
        *count_out = 0;
        return;
    }
    if (!flux_cache_valid || strcmp(flux_cache_path, path) != 0 ||
        flux_cache_mtime != st.st_mtime || flux_cache_size != st.st_size ||
        flux_cache_ino != st.st_ino) {
        parse_flux_file(path, now);
        snprintf(flux_cache_path, sizeof(flux_cache_path), "%s", path);
        flux_cache_mtime = st.st_mtime;
        flux_cache_size = st.st_size;
        flux_cache_ino = st.st_ino;
        flux_cache_valid = 1;
    }

    int lo = 0, hi = flux_event_count;
    while (lo < hi) {
        int mid = lo + (hi - lo) / 2;
        if (flux_events[mid].ts < now)
            lo = mid + 1;
        else
            hi = mid;
    }
    {
        long horizon = now + 24L * 60 * 60;
        for (int i = lo; i < flux_event_count && n < max_lines; i++) {
            if (flux_events[i].ts > horizon)
                break;
            long diff_min = flux_events[i].ts / 60 - now / 60;
            long hrs, mins;
            if (diff_min < 0)
                diff_min = 0;
            hrs = diff_min / 60;
            mins = diff_min % 60;
            if (hrs < 100)
                snprintf(lines[n], 256, "+%02ld:%02ld %s", hrs, mins, flux_events[i].text);
            else
                snprintf(lines[n], 256, "+%ld:%02ld %s", hrs, mins, flux_events[i].text);
            n++;
        }
    }
    *count_out = n;
}

/* ---- notification drawer list (KompaktX semantics) ---- */

struct strlist {
    int n;
    char items[32][80];
};

static int rd_varint(const unsigned char *b, size_t len, size_t *pos, uint64_t *val) {
    uint64_t v = 0;
    int shift = 0;
    while (*pos < len && shift < 64) {
        unsigned char c = b[(*pos)++];
        v |= (uint64_t)(c & 0x7f) << shift;
        if (!(c & 0x80)) {
            *val = v;
            return 1;
        }
        shift += 7;
    }
    return 0;
}

static int pb_skip(const unsigned char *b, size_t len, size_t *pos, int wire) {
    uint64_t v;
    switch (wire) {
    case 0: return rd_varint(b, len, pos, &v);
    case 1: if (*pos + 8 > len) return 0; *pos += 8; return 1;
    case 2:
        if (!rd_varint(b, len, pos, &v) || v > len - *pos) return 0;
        *pos += (size_t)v;
        return 1;
    case 5: if (*pos + 4 > len) return 0; *pos += 4; return 1;
    default: return 0;
    }
}

static void pb_add_stringset(const unsigned char *b, size_t len, struct strlist *sl) {
    size_t pos = 0;
    while (pos < len) {
        uint64_t tag;
        if (!rd_varint(b, len, &pos, &tag)) break;
        int f = (int)(tag >> 3), w = (int)(tag & 7);
        if (w == 2) {
            uint64_t l;
            if (!rd_varint(b, len, &pos, &l) || l > len - pos) break;
            if (f == 1 && sl->n < 32) {
                size_t n = (size_t)l < sizeof(sl->items[0]) - 1 ? (size_t)l : sizeof(sl->items[0]) - 1;
                memcpy(sl->items[sl->n], b + pos, n);
                sl->items[sl->n][n] = 0;
                sl->n++;
            }
            pos += (size_t)l;
        } else if (!pb_skip(b, len, &pos, w)) {
            break;
        }
    }
}

static void pb_pref_value(const unsigned char *b, size_t len, struct strlist *hidden) {
    size_t pos = 0;
    while (pos < len) {
        uint64_t tag;
        if (!rd_varint(b, len, &pos, &tag)) break;
        int f = (int)(tag >> 3), w = (int)(tag & 7);
        if (w == 2) {
            uint64_t l;
            if (!rd_varint(b, len, &pos, &l) || l > len - pos) break;
            if (f == 6)
                pb_add_stringset(b + pos, (size_t)l, hidden);
            pos += (size_t)l;
        } else if (!pb_skip(b, len, &pos, w)) {
            break;
        }
    }
}

static void pb_map_entry(const unsigned char *b, size_t len, struct strlist *hidden) {
    size_t pos = 0;
    const unsigned char *vptr = NULL;
    size_t vlen = 0;
    int is_hidden = 0;

    while (pos < len) {
        uint64_t tag;
        if (!rd_varint(b, len, &pos, &tag)) break;
        int f = (int)(tag >> 3), w = (int)(tag & 7);
        if (w == 2) {
            uint64_t l;
            if (!rd_varint(b, len, &pos, &l) || l > len - pos) break;
            if (f == 1 && l == strlen("hidden_noti_apps") &&
                memcmp(b + pos, "hidden_noti_apps", (size_t)l) == 0)
                is_hidden = 1;
            else if (f == 2) {
                vptr = b + pos;
                vlen = (size_t)l;
            }
            pos += (size_t)l;
        } else if (!pb_skip(b, len, &pos, w)) {
            break;
        }
    }
    if (is_hidden && vptr)
        pb_pref_value(vptr, vlen, hidden);
}

static void read_hidden_noti_apps(struct strlist *hidden) {
    static unsigned char b[65536];
    size_t len;
    int fd = open(KOMPAKTX_PREFS, O_RDONLY);
    size_t pos = 0;
    ssize_t n;

    hidden->n = 0;
    if (fd < 0)
        return;
    n = read(fd, b, sizeof(b));
    close(fd);
    if (n <= 0)
        return;
    len = (size_t)n;
    while (pos < len) {
        uint64_t tag;
        if (!rd_varint(b, len, &pos, &tag)) break;
        int f = (int)(tag >> 3), w = (int)(tag & 7);
        if (w == 2) {
            uint64_t l;
            if (!rd_varint(b, len, &pos, &l) || l > len - pos) break;
            if (f == 1)
                pb_map_entry(b + pos, (size_t)l, hidden);
            pos += (size_t)l;
        } else if (!pb_skip(b, len, &pos, w)) {
            break;
        }
    }
}

struct label_cache {
    char pkg[80];
    char label[80];
};

static struct label_cache lcache[32];
static int lcache_n;

static const char *lookup_app_label(const char *pkg, char *fallback, size_t cap) {
    int i;
    for (i = 0; i < lcache_n; i++) {
        if (strcmp(lcache[i].pkg, pkg) == 0)
            return lcache[i].label;
    }
    char label[80] = "";
    if (!app_label_for_package(pkg, label, sizeof(label)) || !label[0])
        snprintf(label, sizeof(label), "%s", pkg);
    if (lcache_n < 32) {
        snprintf(lcache[lcache_n].pkg, sizeof(lcache[lcache_n].pkg), "%s", pkg);
        snprintf(lcache[lcache_n].label, sizeof(lcache[lcache_n].label), "%s", label);
        lcache_n++;
        return lcache[lcache_n - 1].label;
    }
    snprintf(fallback, cap, "%s", label);
    return fallback;
}

/* Process one line of the active notification list. */
static int notif_line(char *line, struct strlist *hidden, char *apps, size_t cap,
                      char seen[32][80], int *nseen, int *count) {
    char *pk, *fl, *rec;
    char pkg[80];
    unsigned long flags = 0;
    int i;

    rec = strstr(line, "NotificationRecord(");
    if (!rec) {
        if (strstr(line, "mArchive=") || strstr(line, "Snoozed notifications:"))
            return 1; /* end of active list */
        return 0;
    }
    pk = strstr(rec, "pkg=");
    if (!pk)
        return 0;
    pk += 4;
    size_t k = 0;
    while (pk[k] && pk[k] != ' ' && pk[k] != '\t' && pk[k] != '\n' && k + 1 < sizeof(pkg))
        k++;
    memcpy(pkg, pk, k);
    pkg[k] = 0;
    fl = strstr(pk + k, " flags=");
    if (fl) {
        const char *h = fl + 7;
        if (h[0] == '0' && (h[1] == 'x' || h[1] == 'X'))
            h += 2;
        while (*h) {
            unsigned d;
            if (*h >= '0' && *h <= '9') d = (unsigned)(*h - '0');
            else if (*h >= 'a' && *h <= 'f') d = (unsigned)(*h - 'a' + 10);
            else if (*h >= 'A' && *h <= 'F') d = (unsigned)(*h - 'A' + 10);
            else break;
            flags = (flags << 4) | d;
            h++;
        }
    }
    if (flags & 0x2) /* ongoing: hidden from KompaktX drawer */
        return 0;
    for (i = 0; i < hidden->n; i++) {
        if (strcmp(hidden->items[i], pkg) == 0)
            return 0;
    }
    (*count)++;
    char fb[80];
    const char *label = lookup_app_label(pkg, fb, sizeof(fb));
    for (i = 0; i < *nseen; i++) {
        if (strcmp(seen[i], label) == 0)
            return 0;
    }
    if (*nseen < 32) {
        snprintf(seen[*nseen], sizeof(seen[*nseen]), "%s", label);
        (*nseen)++;
        size_t cur = strlen(apps);
        if (cur)
            snprintf(apps + cur, cap - cur, ", %s", label);
        else
            snprintf(apps, cap, "%s", label);
    }
    return 0;
}

/* Returns N and fills apps with comma-separated labels (deduplicated). */
static int read_drawer_notifications(char *apps, size_t cap) {
    struct strlist hidden;
    FILE *p;
    static char buf[65536];
    size_t used = 0;
    int in_list = 0, count = 0, done = 0, fd;
    char seen[32][80];
    int nseen = 0;

    apps[0] = 0;
    read_hidden_noti_apps(&hidden);
    p = popen("/system/bin/dumpsys notification --noredact 2>/dev/null", "r");
    if (!p)
        return 0;
    fd = fileno(p);
    while (!done) {
        ssize_t n = read(fd, buf + used, sizeof(buf) - 1 - used);
        if (n <= 0)
            break;
        used += (size_t)n;
        buf[used] = 0;
        char *line = buf, *end = buf + used;
        while (line < end && !done) {
            char *nl = memchr(line, '\n', (size_t)(end - line));
            if (!nl)
                break;
            *nl = 0;
            if (!in_list) {
                if (strstr(line, "Notification List:"))
                    in_list = 1;
            } else {
                done = notif_line(line, &hidden, apps, cap, seen, &nseen, &count);
            }
            line = nl + 1;
        }
        if (!done) {
            size_t rem = (size_t)(end - line);
            if (rem == sizeof(buf) - 1)
                rem = 0;
            memmove(buf, line, rem);
            used = rem;
        }
    }
    pclose(p);
    return count;
}

/* ---- drawing ---- */

struct tok {
    const struct kc_glyph *g;
    int space;
};

static int tokenize(const char *s, struct tok *toks, int max, int small) {
    const unsigned char *p = (const unsigned char *)s;
    const struct kc_glyph *ascii = small ? g_ascii_s : g_ascii;
    const struct kc_glyph *extra = small ? g_extra_s : g_extra;
    int n = 0;

    while (*p && n < max) {
        unsigned char c = *p;
        struct tok *t = &toks[n];
        t->g = NULL;
        t->space = 0;
        if (c == ' ') {
            t->space = 1;
            p++;
        } else if (c >= 0x20 && c <= 0x7e) {
            t->g = &ascii[c - 0x20];
            p++;
        } else if (c == 0xc2 && p[1] == 0xb7) {
            t->g = &extra[KC_EXTRA_DOT];
            p += 2;
        } else if (c == 0xc2 && p[1] == 0xb0) {
            t->g = &extra[KC_EXTRA_DEGREE];
            p += 2;
        } else if (c == 0xe2 && p[1] == 0x80 && p[2] == 0xa6) {
            t->g = &extra[KC_EXTRA_ELLIPSIS];
            p += 3;
        } else {
            p++;
            continue;
        }
        n++;
    }
    return n;
}

static void draw_line(const char *s, int baseline, int max_width, int small) {
    struct tok toks[512];
    struct tok ell;
    int n = tokenize(s, toks, 512, small);
    int total = 0;
    int space_adv = small ? KC_SPACE_ADV_S : KC_SPACE_ADV;

    for (int i = 0; i < n; i++)
        total += toks[i].g ? toks[i].g->advance : space_adv;

    if (max_width > 0 && total > max_width) {
        ell.g = small ? &g_extra_s[KC_EXTRA_ELLIPSIS] : &g_extra[KC_EXTRA_ELLIPSIS];
        ell.space = 0;
        while (n > 0 && total + (int)ell.g->advance > max_width) {
            n--;
            total -= toks[n].g ? toks[n].g->advance : space_adv;
        }
        while (n > 0 && toks[n - 1].space) {
            n--;
            total -= space_adv;
        }
        if (n < 512) {
            toks[n++] = ell;
            total += ell.g->advance;
        }
    }

    int x = (W - total) / 2;
    if (x < 0) x = 0;
    for (int i = 0; i < n; i++) {
        if (toks[i].g) {
            blit(toks[i].g, x, baseline);
        }
        x += toks[i].g ? toks[i].g->advance : space_adv;
    }
}

static int text_width(const char *s, int small) {
    struct tok toks[128];
    int n = tokenize(s, toks, 128, small);
    int total = 0;
    int space_adv = small ? KC_SPACE_ADV_S : KC_SPACE_ADV;

    for (int i = 0; i < n; i++)
        total += toks[i].g ? toks[i].g->advance : space_adv;
    return total;
}

static void draw_text_at(const char *s, int baseline, int x, int small) {
    struct tok toks[128];
    int n = tokenize(s, toks, 128, small);
    int space_adv = small ? KC_SPACE_ADV_S : KC_SPACE_ADV;

    for (int i = 0; i < n; i++) {
        if (toks[i].g)
            blit(toks[i].g, x, baseline);
        x += toks[i].g ? toks[i].g->advance : space_adv;
    }
}

static void draw_status_line(const char *bat, const struct weather_info *w, int charging) {
    char temp[16];
    const char *sep = " \xc2\xb7 ";
    const int gap = 10;
    const int center_y = 362;

    if (w->have)
        snprintf(temp, sizeof(temp), "%d\xc2\xb0", w->temp);
    else
        snprintf(temp, sizeof(temp), "--\xc2\xb0");

    int icon_w = charging ? iscale(19) : iscale(21);
    int w_bat = text_width(bat, 0);
    int w_sep = text_width(sep, 0);
    int w_temp = text_width(temp, 0);
    int weather_w = w->have ? iscale(24) : 0;
    int total = icon_w + gap + w_bat + w_sep + w_temp +
                (w->have ? gap + weather_w : 0);
    int x = (W - total) / 2;
    if (x < 0)
        x = 0;

    if (charging)
        draw_plug_icon(x, center_y - iscale(10));
    else
        draw_battery_icon(x, center_y - iscale(6));
    x += icon_w + gap;
    draw_text_at(bat, 379, x, 0);
    x += w_bat;
    draw_text_at(sep, 379, x, 0);
    x += w_sep;
    draw_text_at(temp, 379, x, 0);
    x += w_temp;
    if (w->have)
        draw_weather_icon(x + gap, center_y - iscale(11), w->sev);
}

static void check_notif_prefs_change(void) {
    struct stat st;
    if (stat(KOMPAKTX_PREFS, &st) == 0 &&
        (!kx_prefs_valid || st.st_mtime != kx_prefs_mtime ||
         st.st_size != kx_prefs_size || st.st_ino != kx_prefs_ino)) {
        kx_prefs_mtime = st.st_mtime;
        kx_prefs_size = st.st_size;
        kx_prefs_ino = st.st_ino;
        kx_prefs_valid = 1;
        notif_dirty = 1;
    }
}

static void render(long now) {
    int year, mon, day, hour, min;
    char tbuf[8], bat[16], date[32], status[160];
    const struct kc_glyph *tg[8];

    load_kclock_config();
    epoch_to_utc(now, &year, &mon, &day, &hour, &min);
    memset(fb, 0xff, sizeof(fb));

    /* Line 1: bold H:mm */
    int tn = 0;
    if (hour >= 10)
        tbuf[tn++] = (char)('0' + hour / 10);
    tbuf[tn++] = (char)('0' + hour % 10);
    tbuf[tn++] = ':';
    tbuf[tn++] = (char)('0' + min / 10);
    tbuf[tn++] = (char)('0' + min % 10);

    int total = 0;
    for (int i = 0; i < tn; i++) {
        tg[i] = (tbuf[i] == ':') ? &g_time[10] : &g_time[tbuf[i] - '0'];
        total += tg[i]->advance;
    }
    int x = (W - total) / 2;
    for (int i = 0; i < tn; i++) {
        blit(tg[i], x, 239);
        x += tg[i]->advance;
    }

    int bat_pct = read_int_file(BATTERY_CAPACITY);
    if (bat_pct >= 0 && bat_pct <= 100)
        last_battery = bat_pct;
    if (last_battery >= 0)
        snprintf(bat, sizeof(bat), "%d%%", last_battery);
    else
        snprintf(bat, sizeof(bat), "--%%");

    check_notif_prefs_change();
    if (!weather_cache.have || now >= weather_refresh_at) {
        struct weather_info wi;
        if (read_weather(&wi)) {
            weather_cache = wi;
            weather_refresh_at = now + 3300;
            fprintf(stderr, "kclockd: weather temp=%d sev=%d\n", wi.temp, wi.sev);
        }
    }
    if (weather_cache.have) {
        int sev = weather_window_sev(now);
        weather_cache.sev = sev ? sev : weather_fallback_sev;
    }
    if (notif_dirty || !notif_watch_ok) {
        char apps[640];
        int ncount = read_drawer_notifications(apps, sizeof(apps));
        if (ncount > 0)
            snprintf(cur_notif, sizeof(cur_notif), "[%d] %s", ncount, apps);
        else
            snprintf(cur_notif, sizeof(cur_notif), "[0]");
        fprintf(stderr, "kclockd: notif=[%s]\n", cur_notif);
        notif_dirty = 0;
    }

    snprintf(date, sizeof(date), "%04d/%02d/%02d", year, mon + 1, day);
    if (weather_cache.have)
        snprintf(status, sizeof(status), "%s \xc2\xb7 %d\xc2\xb0",
                 bat, weather_cache.temp);
    else
        snprintf(status, sizeof(status), "%s \xc2\xb7 --\xc2\xb0", bat);

    find_next_events(now, cur_events, 3, &cur_nevents);
    snprintf(cur_status, sizeof(cur_status), "%s", status);

    int charging = charger_connected();
    draw_line(date, 321, 0, 0);
    draw_status_line(bat, &weather_cache, charging);
    int base = 466;
    draw_line(cur_notif, base, LINE_MAX_WIDTH, 1);
    base += 58;
    for (int i = 0; i < cur_nevents; i++) {
        draw_line(cur_events[i], base, LINE_MAX_WIDTH, 1);
        base += 58;
    }
}

static int write_frame(int fd) {
    const char *p = (const char *)fb;
    size_t off = 0;

    if (lseek(fd, 0, SEEK_SET) < 0)
        return -1;
    while (off < IMG_BYTES) {
        ssize_t n = write(fd, p + off, IMG_BYTES - off);
        if (n < 0) {
            if (errno == EINTR)
                continue;
            return -1;
        }
        if (n == 0)
            return -1;
        off += (size_t)n;
    }
    return 0;
}

static void next_target(const struct timespec *now, int off, struct timespec *target) {
    time_t chosen = 0;
    if (off) {
        const long period = 300;
        time_t base = (now->tv_sec / period) * period;
        chosen = (now->tv_sec == base && now->tv_nsec < 50000000L)
            ? base : base + period;
    }
    long alert_at = next_alert_time(now->tv_sec);
    if (alert_at && (!chosen || alert_at < chosen))
        chosen = alert_at;
    target->tv_sec = chosen;
    target->tv_nsec = 50000000L;
}

static void sleep_one(void) {
    struct timespec ts = {1, 0};
    nanosleep(&ts, NULL);
}

static void update_frame(int fd) {
    struct timespec now;
    clock_gettime(CLOCK_REALTIME, &now);
    render(now.tv_sec);
    write_frame(fd);
}

int main(void) {
    int fd;
    int off;
    int tfd;
    struct timespec now;

    for (;;) {
        fd = open("/dev/kclock", O_RDWR);
        if (fd >= 0)
            break;
        sleep_one();
    }

    tfd = timerfd_create(CLOCK_REALTIME_ALARM, TFD_NONBLOCK | TFD_CLOEXEC);
    if (tfd < 0)
        tfd = timerfd_create(CLOCK_REALTIME, TFD_NONBLOCK | TFD_CLOEXEC);
    if (tfd < 0) {
        fprintf(stderr, "kclockd: timerfd_create failed: %s\n", strerror(errno));
        return 1;
    }

    int cpu_tfd = timerfd_create(CLOCK_MONOTONIC, TFD_NONBLOCK | TFD_CLOEXEC);
    int cpu_pending = 0;

    {
        int mfd = open(NOTIF_MARKER, O_CREAT | O_RDWR | O_CLOEXEC, 0666);
        if (mfd >= 0) {
            fchmod(mfd, 0666);
            close(mfd);
        }
        ifd = inotify_init1(IN_NONBLOCK | IN_CLOEXEC);
        if (ifd >= 0) {
            if (inotify_add_watch(ifd, NOTIF_MARKER,
                                  IN_MODIFY | IN_CLOSE_WRITE | IN_ATTRIB |
                                  IN_MOVED_TO | IN_CREATE) >= 0)
                notif_watch_ok = 1;
            inotify_add_watch(ifd, KOMPAKTX_DATASTORE,
                              IN_MODIFY | IN_CLOSE_WRITE | IN_MOVED_TO |
                              IN_CREATE | IN_ATTRIB);
            config_watch_wd = inotify_add_watch(ifd, "/data/misc",
                              IN_MODIFY | IN_CLOSE_WRITE | IN_MOVED_TO |
                              IN_MOVED_FROM | IN_CREATE | IN_DELETE | IN_ATTRIB);
            weather_watch_wd = inotify_add_watch(ifd,
                              "/data/data/com.mudita.weather/databases",
                              IN_MODIFY | IN_CLOSE_WRITE | IN_MOVED_TO |
                              IN_MOVED_FROM | IN_CREATE | IN_DELETE | IN_ATTRIB);
        }
    }

    load_kclock_config();
    update_flux_watch();
    off = ioctl(fd, KCLOCK_IOC_GET_STATE) == 1;
    update_frame(fd);
    if (off)
        ioctl(fd, KCLOCK_IOC_REFRESH_CLEAR);
    if (off) {
        if (access(CPU_IDLE_STATE, F_OK) == 0) {
            cpu_applied = 1;
        } else if (cpu_tfd >= 0) {
            struct itimerspec cts;
            memset(&cts, 0, sizeof(cts));
            cts.it_value.tv_sec = CPU_IDLE_DELAY_SEC;
            timerfd_settime(cpu_tfd, 0, &cts, NULL);
            cpu_pending = 1;
        }
    } else if (access(CPU_IDLE_STATE, F_OK) == 0) {
        cpu_restore();
    }
    fprintf(stderr, "kclockd: started off=%d battery=%d\n", off, last_battery);
    fprintf(stderr, "kclockd: status=[%s] notif=[%s]\n", cur_status, cur_notif);
    for (int i = 0; i < cur_nevents; i++)
        fprintf(stderr, "kclockd: event%d=[%s]\n", i + 1, cur_events[i]);

    for (;;) {
        struct itimerspec its;
        struct pollfd pfds[4];
        int nfds = 2;
        int ifd_idx = -1;
        int cpu_idx = -1;
        int pr;

        clock_gettime(CLOCK_REALTIME, &now);
        load_kclock_config();
        if (update_flux_watch()) {
            flux_cache_valid = 0;
            find_next_events(now.tv_sec, cur_events, 3, &cur_nevents);
        }
        check_flux_alerts(now.tv_sec);
        memset(&its, 0, sizeof(its));
        long alert_at = next_alert_time(now.tv_sec);
        if (off || alert_at > 0) {
            next_target(&now, off, &its.it_value);
            if (timerfd_settime(tfd, TFD_TIMER_ABSTIME, &its, NULL) < 0)
                fprintf(stderr, "kclockd: timerfd_settime failed: %s\n", strerror(errno));
        } else if (timerfd_settime(tfd, 0, &its, NULL) < 0) {
            fprintf(stderr, "kclockd: timerfd_settime disarm failed: %s\n", strerror(errno));
        }

        pfds[0].fd = fd;
        pfds[0].events = POLLIN;
        pfds[1].fd = tfd;
        pfds[1].events = POLLIN;
        if (ifd >= 0) {
            ifd_idx = nfds;
            pfds[ifd_idx].fd = ifd;
            pfds[ifd_idx].events = POLLIN;
            pfds[ifd_idx].revents = 0;
            nfds++;
        }
        if (cpu_tfd >= 0) {
            cpu_idx = nfds;
            pfds[cpu_idx].fd = cpu_tfd;
            pfds[cpu_idx].events = POLLIN;
            pfds[cpu_idx].revents = 0;
            nfds++;
        }
        pr = poll(pfds, nfds, -1);
        if (pr < 0) {
            if (errno != EINTR)
                sleep_one();
            continue;
        }

        if (cpu_idx >= 0 && (pfds[cpu_idx].revents & POLLIN)) {
            uint64_t exp;
            while (read(cpu_tfd, &exp, sizeof(exp)) > 0) {}
            if (cpu_pending && off && !cpu_applied) {
                cpu_pending = 0;
                cpu_apply_min();
            }
        }
        if (pfds[0].revents & (POLLIN | POLLERR | POLLHUP)) {
            unsigned char state;
            if (read(fd, &state, 1) == 1) {
                int new_off = state != 0;
                if (new_off != off) {
                    off = new_off;
                    if (off) {
                        update_frame(fd);
                        ioctl(fd, KCLOCK_IOC_REFRESH_CLEAR);
                        if (cpu_tfd >= 0 && !cpu_applied) {
                            struct itimerspec cts;
                            memset(&cts, 0, sizeof(cts));
                            cts.it_value.tv_sec = CPU_IDLE_DELAY_SEC;
                            timerfd_settime(cpu_tfd, 0, &cts, NULL);
                            cpu_pending = 1;
                        }
                    } else {
                        cpu_pending = 0;
                        if (cpu_tfd >= 0) {
                            struct itimerspec cts;
                            memset(&cts, 0, sizeof(cts));
                            timerfd_settime(cpu_tfd, 0, &cts, NULL);
                        }
                        if (cpu_applied || access(CPU_IDLE_STATE, F_OK) == 0)
                            cpu_restore();
                    }
                }
            }
        }
        if (pfds[1].revents & POLLIN) {
            uint64_t exp;
            ssize_t n;
            do {
                n = read(tfd, &exp, sizeof(exp));
            } while (n < 0 && errno == EINTR);
            struct timespec tnow;
            clock_gettime(CLOCK_REALTIME, &tnow);
            check_flux_alerts(tnow.tv_sec);
            if (off) {
                update_frame(fd);
                ioctl(fd, KCLOCK_IOC_REFRESH);
            }
        }
        if (ifd_idx >= 0 && (pfds[ifd_idx].revents & POLLIN)) {
            char ibuf[8192] __attribute__((aligned(__alignof__(struct inotify_event))));
            int notif_changed = 0, flux_changed = 0, config_changed = 0, weather_changed = 0;
            for (;;) {
                ssize_t len = read(ifd, ibuf, sizeof(ibuf));
                if (len <= 0)
                    break;
                for (char *ptr = ibuf; ptr < ibuf + len; ) {
                    struct inotify_event *ev = (struct inotify_event *)ptr;
                    if (ev->wd == flux_watch_wd) {
                        if (ev->len && strcmp(ev->name, flux_watch_base) == 0)
                            flux_changed = 1;
                    } else if (ev->wd == config_watch_wd) {
                        if (ev->len && strcmp(ev->name, "kclock_config") == 0)
                            config_changed = 1;
                    } else if (ev->wd == weather_watch_wd) {
                        weather_changed = 1;
                    } else {
                        notif_changed = 1;
                    }
                    ptr += sizeof(struct inotify_event) + ev->len;
                }
            }
            if (config_changed) {
                load_kclock_config();
                if (update_flux_watch()) {
                    flux_cache_valid = 0;
                    flux_changed = 1;
                }
            }
            if (flux_changed) {
                flux_cache_valid = 0;
                struct timespec tnow;
                clock_gettime(CLOCK_REALTIME, &tnow);
                if (off) {
                    update_frame(fd);
                    ioctl(fd, KCLOCK_IOC_REFRESH);
                } else {
                    find_next_events(tnow.tv_sec, cur_events, 3, &cur_nevents);
                }
            }
            if (weather_changed) {
                weather_refresh_at = 0;
                if (off) {
                    update_frame(fd);
                    ioctl(fd, KCLOCK_IOC_REFRESH);
                }
            }
            if (notif_changed) {
                notif_dirty = 1;
                if (off) {
                    update_frame(fd);
                    ioctl(fd, KCLOCK_IOC_REFRESH);
                }
            }
        }
    }
}
