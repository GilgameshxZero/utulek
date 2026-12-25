#ifndef NEWSBOAT_WIN_COMPAT_H_
#define NEWSBOAT_WIN_COMPAT_H_
#ifdef _WIN32
#include <stddef.h>
#include <wchar.h>
#ifdef __cplusplus
extern "C" {
#endif
int wcwidth(wchar_t wc);
int wcswidth(const wchar_t *s, size_t n);
#ifdef __cplusplus
}
#endif
#endif
#endif
