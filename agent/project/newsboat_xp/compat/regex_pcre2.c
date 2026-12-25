#ifdef _WIN32
#define PCRE2_CODE_UNIT_WIDTH 8
#include <pcre2posix.h>
#include <stdlib.h>
#include <string.h>

static char *copy_message(const char *message)
{
	size_t len = strlen(message) + 1;
	char *copy = malloc(len);
	if (copy) {
		memcpy(copy, message, len);
	}
	return copy;
}

void *nb_regex_compile(const char *pattern, int cflags, char **errmsg)
{
	regex_t *regex = malloc(sizeof(*regex));
	if (!regex) {
		*errmsg = copy_message("out of memory");
		return NULL;
	}
	const int rc = regcomp(regex, pattern, cflags);
	if (rc != 0) {
		char buffer[256];
		regerror(rc, regex, buffer, sizeof(buffer));
		*errmsg = copy_message(buffer);
		free(regex);
		return NULL;
	}
	return regex;
}

/* Returns 0 for a match, 1 for no match, -1 for an error. */
int nb_regex_match(void *handle, const char *input, size_t nmatch,
	long *starts, long *ends, int eflags, char **errmsg)
{
	regex_t *regex = handle;
	regmatch_t stack_matches[16];
	regmatch_t *matches = stack_matches;
	if (nmatch > 16) {
		matches = malloc(nmatch * sizeof(*matches));
		if (!matches) {
			*errmsg = copy_message("out of memory");
			return -1;
		}
	}
	const int rc = regexec(regex, input, nmatch, matches, eflags);
	if (rc == 0) {
		for (size_t i = 0; i < nmatch; i++) {
			starts[i] = matches[i].rm_so;
			ends[i] = matches[i].rm_eo;
		}
		if (matches != stack_matches) {
			free(matches);
		}
		return 0;
	}
	if (matches != stack_matches) {
		free(matches);
	}
	if (rc == REG_NOMATCH) {
		return 1;
	}
	char buffer[256];
	regerror(rc, regex, buffer, sizeof(buffer));
	*errmsg = copy_message(buffer);
	return -1;
}

void nb_regex_free(void *handle)
{
	regex_t *regex = handle;
	if (regex) {
		regfree(regex);
		free(regex);
	}
}
#endif
