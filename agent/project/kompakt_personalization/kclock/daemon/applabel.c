/* Resolve Android application labels from an APK's binary manifest and
 * resources.arsc without depending on Android framework code. */
#include "applabel.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include "zlib.h"

static unsigned rd16(const unsigned char *p) {
    return (unsigned)p[0] | ((unsigned)p[1] << 8);
}

static unsigned rd32(const unsigned char *p) {
    return (unsigned)p[0] | ((unsigned)p[1] << 8) |
           ((unsigned)p[2] << 16) | ((unsigned)p[3] << 24);
}

struct strpool {
    const unsigned char *base;
    size_t len;
    unsigned count;
    unsigned header_size;
    unsigned strings_start;
    int utf8;
};

static int pool_init(struct strpool *p, const unsigned char *chunk, size_t avail) {
    unsigned ctype, csize;

    if (avail < 28)
        return 0;
    ctype = rd16(chunk);
    csize = rd32(chunk + 4);
    if (ctype != 0x0001 || csize > avail || csize < 28)
        return 0;
    p->base = chunk;
    p->len = csize;
    p->header_size = rd16(chunk + 2);
    p->count = rd32(chunk + 8);
    p->strings_start = rd32(chunk + 20);
    p->utf8 = (rd32(chunk + 16) & 0x100) != 0;
    if (p->header_size < 28 || p->header_size + (size_t)p->count * 4 > csize)
        return 0;
    if (p->strings_start > csize)
        return 0;
    return 1;
}

static int pool_get(const struct strpool *p, unsigned idx, char *out, size_t cap) {
    unsigned off;
    const unsigned char *s, *end;
    size_t o = 0;

    if (!cap)
        return 0;
    out[0] = 0;
    if (idx >= p->count)
        return 0;
    off = rd32(p->base + p->header_size + idx * 4);
    if (p->strings_start + off >= p->len)
        return 0;
    s = p->base + p->strings_start + off;
    end = p->base + p->len;
    if (p->utf8) {
        unsigned blen;
        if (s >= end) return 0;
        if (*s++ & 0x80) {
            if (s >= end) return 0;
            s++;
        }
        if (s >= end) return 0;
        blen = *s++;
        if (blen & 0x80) {
            if (s >= end) return 0;
            blen = ((blen & 0x7f) << 8) | *s++;
        }
        if (s + blen > end) return 0;
        if (blen >= cap) blen = (unsigned)(cap - 1);
        memcpy(out, s, blen);
        out[blen] = 0;
        return 1;
    } else {
        unsigned n, i;
        if (s + 2 > end) return 0;
        n = rd16(s);
        s += 2;
        if (n & 0x8000) {
            if (s + 2 > end) return 0;
            n = ((n & 0x7fff) << 16) | rd16(s);
            s += 2;
        }
        if (s + (size_t)n * 2 > end) return 0;
        for (i = 0; i < n; i++) {
            unsigned cp = rd16(s + i * 2);
            if (cp >= 0xd800 && cp <= 0xdbff && i + 1 < n) {
                unsigned lo = rd16(s + (i + 1) * 2);
                if (lo >= 0xdc00 && lo <= 0xdfff) {
                    cp = 0x10000 + ((cp - 0xd800) << 10) + (lo - 0xdc00);
                    i++;
                }
            }
            if (cp < 0x80) {
                if (o + 1 >= cap) break;
                out[o++] = (char)cp;
            } else if (cp < 0x800) {
                if (o + 2 >= cap) break;
                out[o++] = (char)(0xc0 | (cp >> 6));
                out[o++] = (char)(0x80 | (cp & 0x3f));
            } else if (cp < 0x10000) {
                if (o + 3 >= cap) break;
                out[o++] = (char)(0xe0 | (cp >> 12));
                out[o++] = (char)(0x80 | ((cp >> 6) & 0x3f));
                out[o++] = (char)(0x80 | (cp & 0x3f));
            } else {
                if (o + 4 >= cap) break;
                out[o++] = (char)(0xf0 | (cp >> 18));
                out[o++] = (char)(0x80 | ((cp >> 12) & 0x3f));
                out[o++] = (char)(0x80 | ((cp >> 6) & 0x3f));
                out[o++] = (char)(0x80 | (cp & 0x3f));
            }
        }
        out[o] = 0;
        return 1;
    }
}

static int zip_extract(FILE *f, const char *want, unsigned char **out, size_t *outlen) {
    long fsize;
    unsigned char *tail = NULL, *cd = NULL, *comp = NULL;
    long tail_len;
    long i;
    unsigned cd_off, cd_size, pos;
    size_t want_len = strlen(want);
    int found = 0;

    *out = NULL;
    *outlen = 0;
    if (fseek(f, 0, SEEK_END) != 0)
        return 0;
    fsize = ftell(f);
    if (fsize < 22)
        return 0;
    tail_len = fsize < 65557 ? fsize : 65557;
    tail = malloc((size_t)tail_len);
    if (!tail)
        return 0;
    if (fseek(f, fsize - tail_len, SEEK_SET) != 0 ||
        fread(tail, 1, (size_t)tail_len, f) != (size_t)tail_len)
        goto done;
    for (i = tail_len - 22; i >= 0; i--) {
        if (tail[i] == 'P' && tail[i + 1] == 'K' &&
            tail[i + 2] == 5 && tail[i + 3] == 6) {
            cd_size = rd32(tail + i + 12);
            cd_off = rd32(tail + i + 16);
            goto eocd;
        }
    }
    goto done;
eocd:
    if ((long)cd_off >= fsize || (long)cd_off + (long)cd_size > fsize)
        goto done;
    cd = malloc(cd_size ? cd_size : 1);
    if (!cd)
        goto done;
    if (fseek(f, cd_off, SEEK_SET) != 0 ||
        fread(cd, 1, cd_size, f) != cd_size)
        goto done;
    pos = 0;
    while (pos + 46 <= cd_size) {
        unsigned nlen, elen, clen, method, comp_size, uncomp_size, lho;
        const char *name;
        size_t total;
        unsigned char lh[30];
        unsigned long data_off;

        if (rd32(cd + pos) != 0x02014b50)
            break;
        method = rd16(cd + pos + 10);
        comp_size = rd32(cd + pos + 20);
        uncomp_size = rd32(cd + pos + 24);
        nlen = rd16(cd + pos + 28);
        elen = rd16(cd + pos + 30);
        clen = rd16(cd + pos + 32);
        lho = rd32(cd + pos + 42);
        total = 46 + (size_t)nlen + elen + clen;
        if (pos + total > cd_size)
            break;
        name = (const char *)(cd + pos + 46);
        if (want_len == nlen && memcmp(name, want, nlen) == 0) {
            if (fseek(f, lho, SEEK_SET) != 0 || fread(lh, 1, 30, f) != 30)
                goto done;
            data_off = (unsigned long)lho + 30 + rd16(lh + 26) + rd16(lh + 28);
            if (comp_size > 64u * 1024 * 1024)
                goto done;
            comp = malloc(comp_size ? comp_size : 1);
            if (!comp)
                goto done;
            if (fseek(f, (long)data_off, SEEK_SET) != 0 ||
                fread(comp, 1, comp_size, f) != comp_size)
                goto done;
            if (method == 0) {
                *out = comp;
                *outlen = comp_size;
                comp = NULL;
                found = 1;
                goto done;
            } else if (method == 8) {
                z_stream zs;
                int zr;
                unsigned char *raw;
                if (uncomp_size > 64u * 1024 * 1024)
                    goto done;
                raw = malloc(uncomp_size ? uncomp_size : 1);
                if (!raw)
                    goto done;
                memset(&zs, 0, sizeof(zs));
                zs.next_in = comp;
                zs.avail_in = comp_size;
                zs.next_out = raw;
                zs.avail_out = uncomp_size;
                if (inflateInit2(&zs, -MAX_WBITS) != Z_OK) {
                    free(raw);
                    goto done;
                }
                zr = inflate(&zs, Z_FINISH);
                inflateEnd(&zs);
                if (zr != Z_STREAM_END) {
                    free(raw);
                    goto done;
                }
                *out = raw;
                *outlen = zs.total_out;
                found = 1;
                goto done;
            }
            goto done;
        }
        pos += (unsigned)total;
    }
done:
    free(tail);
    free(cd);
    free(comp);
    return found;
}

struct arsc {
    struct strpool gp;
    int have_gp;
    struct {
        unsigned id;
        const unsigned char *base;
        size_t len;
        unsigned header_size;
    } pkgs[8];
    int npkgs;
};

static int arsc_init(struct arsc *a, const unsigned char *b, size_t len) {
    unsigned off, total;

    memset(a, 0, sizeof(*a));
    if (len < 12 || rd16(b) != 0x0002)
        return 0;
    total = rd32(b + 4);
    if (total > len)
        total = (unsigned)len;
    off = rd16(b + 2);
    while (off + 8 <= total) {
        unsigned ctype = rd16(b + off);
        unsigned csize = rd32(b + off + 4);
        if (csize < 8 || off + csize > total)
            break;
        if (ctype == 0x0001 && !a->have_gp) {
            a->have_gp = pool_init(&a->gp, b + off, csize);
        } else if (ctype == 0x0200 && a->npkgs < 8) {
            unsigned id = rd32(b + off + 8);
            unsigned hs = rd16(b + off + 2);
            a->pkgs[a->npkgs].id = id;
            a->pkgs[a->npkgs].base = b + off;
            a->pkgs[a->npkgs].len = csize;
            a->pkgs[a->npkgs].header_size = hs;
            a->npkgs++;
        }
        off += csize;
    }
    return a->have_gp;
}

static int arsc_resolve(struct arsc *a, unsigned rid, char *out, size_t cap, int depth) {
    unsigned pid, tid, eid;
    int pi;

    if (depth > 6)
        return 0;
    pid = (rid >> 24) & 0xff;
    tid = (rid >> 16) & 0xff;
    eid = rid & 0xffff;
    for (pi = 0; pi < a->npkgs; pi++) {
        const unsigned char *base = a->pkgs[pi].base;
        size_t plen = a->pkgs[pi].len;
        unsigned off, hs;
        if (a->pkgs[pi].id != pid)
            continue;
        hs = a->pkgs[pi].header_size;
        off = hs;
        while (off + 8 <= plen) {
            unsigned ctype = rd16(base + off);
            unsigned csize = rd32(base + off + 4);
            if (csize < 8 || off + csize > plen)
                break;
            if (ctype == 0x0201 && csize >= 24) {
                unsigned ths = rd16(base + off + 2);
                unsigned cid = base[off + 8];
                unsigned flags = base[off + 9];
                unsigned ec = rd32(base + off + 12);
                unsigned es = rd32(base + off + 16);
                unsigned csz = rd32(base + off + 20);
                int is_default = 1, k;
                if (cid == tid && csz >= 4 && 20 + csz <= csize) {
                    for (k = 4; k < (int)csz; k++) {
                        if (base[off + 20 + k] != 0) {
                            is_default = 0;
                            break;
                        }
                    }
                } else {
                    is_default = 0;
                }
                if (is_default) {
                    unsigned entry_count = ec;
                    unsigned val = 0xffffffff;
                    int have_off = 0;
                    unsigned entry_off = 0;

                    if (flags & 0x01) { /* sparse */
                        if ((size_t)off + ths + (size_t)ec * 4 > plen)
                            goto next_chunk;
                        for (k = 0; k < (int)ec; k++) {
                            unsigned idx = rd16(base + off + ths + k * 4);
                            if (idx == eid) {
                                entry_off = rd16(base + off + ths + k * 4 + 2) * 4;
                                have_off = 1;
                                break;
                            }
                        }
                    } else if (flags & 0x02) { /* offset16 */
                        if (eid < entry_count &&
                            (size_t)off + ths + (size_t)entry_count * 2 <= plen) {
                            val = rd16(base + off + ths + eid * 2);
                            if (val != 0xffff) {
                                entry_off = val * 4;
                                have_off = 1;
                            }
                        }
                    } else {
                        if (eid < entry_count &&
                            (size_t)off + ths + (size_t)entry_count * 4 <= plen) {
                            val = rd32(base + off + ths + eid * 4);
                            if (val != 0xffffffff) {
                                entry_off = val;
                                have_off = 1;
                            }
                        }
                    }
                    if (have_off && (size_t)es + entry_off + 8 <= csize) {
                        const unsigned char *e = base + off + es + entry_off;
                        unsigned esz = rd16(e);
                        unsigned eflags = rd16(e + 2);
                        if (esz >= 8 && (size_t)es + entry_off + esz + 8 <= csize &&
                            !(eflags & 0x0001)) {
                            unsigned dtype = e[esz + 3];
                            unsigned data = rd32(e + esz + 4);
                            if (dtype == 0x03)
                                return pool_get(&a->gp, data, out, cap);
                            if (dtype == 0x01)
                                return arsc_resolve(a, data, out, cap, depth + 1);
                        }
                    }
                }
            }
next_chunk:
            off += csize;
        }
    }
    return 0;
}

/* Parse binary AndroidManifest.xml and return label as a string or resource id.
 * returns 2 for string in out, 1 for resource id in *ref, 0 if not found. */
static int manifest_label(const unsigned char *d, size_t len, unsigned *ref,
                          char *out, size_t cap) {
    unsigned off, total;
    struct strpool pool;
    int have_pool = 0;

    if (len < 8 || rd16(d) != 0x0003)
        return 0;
    total = rd32(d + 4);
    if (total > len)
        total = (unsigned)len;
    off = rd16(d + 2);
    while (off + 8 <= total) {
        unsigned ctype = rd16(d + off);
        unsigned csize = rd32(d + off + 4);
        if (csize < 8 || off + csize > total)
            break;
        if (ctype == 0x0001 && !have_pool) {
            have_pool = pool_init(&pool, d + off, csize);
        } else if (ctype == 0x0102 && have_pool && csize >= 36) {
            char name[128];
            unsigned astart, asize, acount, k;
            if (!pool_get(&pool, rd32(d + off + 20), name, sizeof(name)))
                goto next;
            if (strcmp(name, "application") != 0)
                goto next;
            astart = rd16(d + off + 24);
            asize = rd16(d + off + 26);
            acount = rd16(d + off + 28);
            if (asize < 20 || 16 + (size_t)astart + (size_t)acount * asize > csize)
                goto next;
            for (k = 0; k < acount; k++) {
                const unsigned char *a = d + off + 16 + astart + k * asize;
                char aname[128];
                unsigned raw, dtype, data;
                if (!pool_get(&pool, rd32(a + 4), aname, sizeof(aname)))
                    continue;
                if (strcmp(aname, "label") != 0)
                    continue;
                raw = rd32(a + 8);
                dtype = a[15];
                data = rd32(a + 16);
                if (dtype == 0x03)
                    return pool_get(&pool, data, out, cap) ? 2 : 0;
                if (dtype == 0x01) {
                    *ref = data;
                    return 1;
                }
                if (raw != 0xffffffff)
                    return pool_get(&pool, raw, out, cap) ? 2 : 0;
            }
        }
next:
        off += csize;
    }
    return 0;
}

int label_from_apk(const char *apk, char *out, size_t outsz) {
    FILE *f = fopen(apk, "rb");
    unsigned char *manifest = NULL, *arsc_buf = NULL;
    size_t mlen = 0, alen = 0;
    unsigned ref = 0;
    int r, ok = 0;
    struct arsc arsc;

    if (!f)
        return 0;
    if (!zip_extract(f, "AndroidManifest.xml", &manifest, &mlen))
        goto done;
    r = manifest_label(manifest, mlen, &ref, out, outsz);
    if (r == 2) {
        ok = 1;
        goto done;
    }
    if (r == 1) {
        if (!zip_extract(f, "resources.arsc", &arsc_buf, &alen))
            goto done;
        if (!arsc_init(&arsc, arsc_buf, alen))
            goto done;
        ok = arsc_resolve(&arsc, ref, out, outsz, 0);
    }
done:
    free(manifest);
    free(arsc_buf);
    fclose(f);
    return ok;
}

#ifdef TEST_APPLABEL
int main(int argc, char **argv) {
    char buf[256];
    int i;
    for (i = 1; i < argc; i++) {
        if (label_from_apk(argv[i], buf, sizeof(buf)))
            printf("%s -> %s\n", argv[i], buf);
        else
            printf("%s -> FAIL\n", argv[i]);
    }
    return 0;
}
#endif

int app_label_for_package(const char *pkg, char *out, size_t outsz) {
    char cmd[256], line[1024], apk[800];
    FILE *p;
    int found = 0;

    if (!outsz)
        return 0;
    out[0] = 0;
    snprintf(cmd, sizeof(cmd), "/system/bin/pm path %s 2>/dev/null", pkg);
    p = popen(cmd, "r");
    if (!p)
        return 0;
    while (fgets(line, sizeof(line), p)) {
        char *c = strstr(line, "package:");
        if (!c)
            continue;
        char *v = c + 8;
        char *e = v;
        while (*e && *e != '\n' && *e != '\r')
            e++;
        *e = 0;
        snprintf(apk, sizeof(apk), "%s", v);
        found = 1;
        break;
    }
    pclose(p);
    if (!found || access(apk, R_OK) != 0)
        return 0;
    if (label_from_apk(apk, out, outsz) && out[0])
        return 1;
    return 0;
}
