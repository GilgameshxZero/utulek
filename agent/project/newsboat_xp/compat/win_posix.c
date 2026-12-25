#ifdef _WIN32
#include "win_posix.h"
#include "sys/utsname.h"
#include "pwd.h"
#include "grp.h"

#include <ctype.h>
#include <stdlib.h>
#include <string.h>
#include <windows.h>

static int read_number(const char **cursor, int digits, int *value)
{
	const char *s = *cursor;
	int result = 0;
	int count = 0;
	while (count < digits && isdigit((unsigned char)*s)) {
		result = result * 10 + (*s - '0');
		s++;
		count++;
	}
	if (count == 0) {
		return 0;
	}
	*cursor = s;
	*value = result;
	return 1;
}

char *nb_strptime(const char *s, const char *format, struct tm *tm)
{
	const char *cursor = s;
	for (; *format; format++) {
		if (*format != '%') {
			if (isspace((unsigned char)*format)) {
				while (isspace((unsigned char)*cursor)) {
					cursor++;
				}
			} else if (*cursor == *format) {
				cursor++;
			} else {
				return NULL;
			}
			continue;
		}
		format++;
		if (*format == '\0') {
			return NULL;
		}
		int value = 0;
		switch (*format) {
		case '%':
			if (*cursor != '%') {
				return NULL;
			}
			cursor++;
			break;
		case 'Y':
			if (!read_number(&cursor, 4, &value)) {
				return NULL;
			}
			tm->tm_year = value - 1900;
			break;
		case 'y':
			if (!read_number(&cursor, 2, &value)) {
				return NULL;
			}
			tm->tm_year = value + (value < 69 ? 2000 : 1900) - 1900;
			break;
		case 'm':
			if (!read_number(&cursor, 2, &value)) {
				return NULL;
			}
			tm->tm_mon = value - 1;
			break;
		case 'd':
			if (!read_number(&cursor, 2, &value)) {
				return NULL;
			}
			tm->tm_mday = value;
			break;
		case 'H':
			if (!read_number(&cursor, 2, &value)) {
				return NULL;
			}
			tm->tm_hour = value;
			break;
		case 'M':
			if (!read_number(&cursor, 2, &value)) {
				return NULL;
			}
			tm->tm_min = value;
			break;
		case 'S':
			if (!read_number(&cursor, 2, &value)) {
				return NULL;
			}
			tm->tm_sec = value;
			break;
		case 'j':
			if (!read_number(&cursor, 3, &value)) {
				return NULL;
			}
			tm->tm_yday = value - 1;
			break;
		default:
			return NULL;
		}
	}
	return (char *)cursor;
}

unsigned int nb_sleep(unsigned int seconds)
{
	Sleep(seconds * 1000u);
	return 0;
}

int uname(struct utsname *buf)
{
	if (!buf) {
		return -1;
	}
	memset(buf, 0, sizeof(*buf));
	strncpy(buf->sysname, "Windows", sizeof(buf->sysname) - 1);
	strncpy(buf->release, "NT", sizeof(buf->release) - 1);
	strncpy(buf->version, "10", sizeof(buf->version) - 1);
	strncpy(buf->machine, "x86_64", sizeof(buf->machine) - 1);
	DWORD size = sizeof(buf->nodename);
	if (!GetComputerNameA(buf->nodename, &size)) {
		strncpy(buf->nodename, "localhost", sizeof(buf->nodename) - 1);
	}
	return 0;
}

static struct passwd current_passwd;
static struct group current_group;

uid_t getuid(void)
{
	return 0;
}

struct passwd *getpwuid(uid_t uid)
{
	(void)uid;
	static char name[256];
	static char home[1024];
	const char *user = getenv("USERNAME");
	if (!user) {
		user = "user";
	}
	const char *homede = getenv("HOME");
	if (!homede) {
		homede = getenv("USERPROFILE");
	}
	if (!homede) {
		homede = "";
	}
	strncpy(name, user, sizeof(name) - 1);
	name[sizeof(name) - 1] = '\0';
	strncpy(home, homede, sizeof(home) - 1);
	home[sizeof(home) - 1] = '\0';
	current_passwd.pw_name = name;
	current_passwd.pw_dir = home;
	current_passwd.pw_uid = 0;
	current_passwd.pw_gid = 0;
	return &current_passwd;
}

struct group *getgrgid(gid_t gid)
{
	(void)gid;
	static char name[] = "group";
	current_group.gr_name = name;
	current_group.gr_gid = 0;
	return &current_group;
}
#endif

#ifdef _WIN32
#include <fcntl.h>
#include <io.h>
#include <sys/stat.h>

int nb_lstat(const char *path, struct stat *buf)
{
	return stat(path, buf);
}

int nb_mkstemp(char *name_template)
{
	size_t len = strlen(name_template);
	if (len < 6 || strcmp(name_template + len - 6, "XXXXXX") != 0) {
		return -1;
	}
	const DWORD pid = GetCurrentProcessId();
	const DWORD tick = GetTickCount();
	for (unsigned int attempt = 0; attempt < 1000; attempt++) {
		const unsigned int value = (pid * 2654435761u) ^ (tick + attempt * 7919u);
		static const char alphabet[] =
			"abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
		for (int i = 0; i < 6; i++) {
			name_template[len - 6 + i] = alphabet[(value >> (i * 4)) % (sizeof(alphabet) - 1)];
		}
		int fd = _open(name_template, _O_CREAT | _O_EXCL | _O_RDWR | _O_BINARY,
				_S_IREAD | _S_IWRITE);
		if (fd != -1) {
			return fd;
		}
	}
	return -1;
}
#endif

#ifdef _WIN32
#include <ctype.h>

char *nb_strcasestr(const char *haystack, const char *needle)
{
	const size_t needle_len = strlen(needle);
	if (needle_len == 0) {
		return (char *)haystack;
	}
	for (const char *h = haystack; *h; h++) {
		size_t i = 0;
		while (i < needle_len && h[i] &&
			tolower((unsigned char)h[i]) == tolower((unsigned char)needle[i])) {
			i++;
		}
		if (i == needle_len) {
			return (char *)h;
		}
	}
	return NULL;
}
#endif

#ifdef _WIN32
#include "glob.h"
#include <windows.h>

static int glob_add(glob_t *pglob, const char *path)
{
	char **new_paths = realloc(pglob->gl_pathv, (pglob->gl_pathc + 2) * sizeof(char *));
	if (!new_paths) {
		return -1;
	}
	pglob->gl_pathv = new_paths;
	char *copy = _strdup(path);
	if (!copy) {
		return -1;
	}
	pglob->gl_pathv[pglob->gl_pathc++] = copy;
	pglob->gl_pathv[pglob->gl_pathc] = NULL;
	return 0;
}

int glob(const char *pattern, int flags, int (*errfunc)(const char *, int), glob_t *pglob)
{
	(void)flags;
	(void)errfunc;
	pglob->gl_pathc = 0;
	pglob->gl_pathv = NULL;
	if (!pattern || !*pattern) {
		return 1;
	}
	WIN32_FIND_DATAA data;
	HANDLE handle = FindFirstFileA(pattern, &data);
	if (handle == INVALID_HANDLE_VALUE) {
		return 1;
	}
	int result = 0;
	do {
		if (data.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) {
			continue;
		}
		/* Replace the last path component of the pattern with the match. */
		const char *last_sep = NULL;
		for (const char *p = pattern; *p; p++) {
			if (*p == '/' || *p == '\\') {
				last_sep = p;
			}
		}
		size_t prefix_len = last_sep ? (size_t)(last_sep - pattern + 1) : 0;
		size_t needed = prefix_len + strlen(data.cFileName) + 1;
		char *full = malloc(needed);
		if (!full) {
			result = 1;
			break;
		}
		memcpy(full, pattern, prefix_len);
		strcpy(full + prefix_len, data.cFileName);
		if (glob_add(pglob, full) != 0) {
			free(full);
			result = 1;
			break;
		}
		free(full);
	} while (FindNextFileA(handle, &data));
	FindClose(handle);
	if (pglob->gl_pathc == 0) {
		globfree(pglob);
		return 1;
	}
	return result;
}

void globfree(glob_t *pglob)
{
	for (size_t i = 0; i < pglob->gl_pathc; i++) {
		free(pglob->gl_pathv[i]);
	}
	free(pglob->gl_pathv);
	pglob->gl_pathv = NULL;
	pglob->gl_pathc = 0;
}
#endif

#ifdef _WIN32
#include <stdio.h>

char *getpass(const char *prompt)
{
	static char buffer[256];
	HANDLE handle = GetStdHandle(STD_INPUT_HANDLE);
	DWORD mode = 0;
	const int is_console = GetConsoleMode(handle, &mode) != 0;
	fputs(prompt, stderr);
	fflush(stderr);
	if (is_console) {
		SetConsoleMode(handle, mode & ~(DWORD)ENABLE_ECHO_INPUT);
	}
	if (!fgets(buffer, sizeof(buffer), stdin)) {
		buffer[0] = '\0';
	}
	if (is_console) {
		SetConsoleMode(handle, mode);
		fputs("\n", stderr);
	}
	const size_t length = strlen(buffer);
	if (length > 0 && (buffer[length - 1] == '\n' || buffer[length - 1] == '\r')) {
		buffer[length - 1] = '\0';
	}
	if (length > 1 && buffer[length - 2] == '\r') {
		buffer[length - 2] = '\0';
	}
	return buffer;
}
#endif
