#ifndef NEWSBOAT_WIN_WINDOWS_WRAPPER_H_
#define NEWSBOAT_WIN_WINDOWS_WRAPPER_H_
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include_next <windows.h>
/* Windows headers define generic names that clash with C++ identifiers. */
#ifdef DELETE
#undef DELETE
#endif
#ifdef ERROR
#undef ERROR
#endif
#ifdef interface
#undef interface
#endif
#ifdef small
#undef small
#endif
#ifdef near
#undef near
#endif
#ifdef far
#undef far
#endif
#endif
