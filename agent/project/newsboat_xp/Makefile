.PHONY: all setup linux windows test clean

JOBS ?=

all: linux windows

setup:
	python3 scripts/prepare.py

linux:
	python3 scripts/build.py --platform linux $(if $(JOBS),-j $(JOBS))

windows:
	python3 scripts/build.py --platform windows $(if $(JOBS),-j $(JOBS))

test:
	python3 tests/check_linux_tui.py

clean:
	chmod -R u+w .obj 2>/dev/null || true
	rm -rf .obj .bin
