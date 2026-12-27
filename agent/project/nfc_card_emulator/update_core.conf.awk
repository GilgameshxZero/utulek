# Rebuild NXP_CORE_CONF in libnfc-nxp.conf with profile UID/ATQA/SAK.
function hex2dec(h,   i,c,v) {
  h = toupper(h); v = 0;
  for (i = 1; i <= length(h); i++) {
    c = substr(h, i, 1);
    v = v * 16 + (index("0123456789ABCDEF", c) - 1);
  }
  return v;
}
function dec2hex(n,   d, hi) {
  d = "0123456789ABCDEF"; n = int(n);
  if (n < 0) n = 0;
  hi = "";
  if (n == 0) return "00";
  while (n > 0) {
    hi = substr(d, (n % 16) + 1, 1) hi;
    n = int(n / 16);
  }
  if (length(hi) < 2) hi = "0" hi;
  return hi;
}
function emit_block(s,   n, i, j, k, nb, b, id, len, val, plines, count, total, seen30, seen31, seen32, seen33, seen58, p) {
  gsub(/[{}]/, " ", s);
  sub(/#.*/, "", s);
  n = split(s, a, /[^0-9A-Fa-f]+/);
  nb = 0;
  for (i = 1; i <= n; i++) {
    if (a[i] != "") {
      nb++; b[nb] = a[i];
    }
  }
  count = 0; total = 0;
  seen30 = seen31 = seen32 = seen33 = seen58 = 0;
  i = 5;
  while (i + 1 <= nb) {
    id = hex2dec(b[i]);
    len = hex2dec(b[i + 1]);
    if (i + 2 + len - 1 > nb) break;
    val = "";
    for (j = 0; j < len; j++) val = val b[i + 2 + j];
    if (id == 48) { val = substr(ATQA, 1, 2); len = 1; seen30 = 1; }
    else if (id == 49) { val = substr(ATQA, 3, 2); len = 1; seen31 = 1; }
    else if (id == 50) { val = SAK; len = 1; seen32 = 1; }
    else if (id == 51) { val = UIDHEX; len = length(UIDHEX) / 2; seen33 = 1; }
    else if (id == 88) { seen58 = 1; }
    p = dec2hex(id) ", " dec2hex(len);
    for (j = 0; j < len; j++) p = p ", " substr(val, j * 2 + 1, 2);
    plines[++count] = p;
    total += 2 + len;
    i += 2 + len;
  }
  if (!seen30) { plines[++count] = "30, 01, " substr(ATQA, 1, 2); total += 3; }
  if (!seen31) { plines[++count] = "31, 01, " substr(ATQA, 3, 2); total += 3; }
  if (!seen32) { plines[++count] = "32, 01, " SAK; total += 3; }
  if (!seen33) {
    p = "33, " dec2hex(length(UIDHEX) / 2);
    for (j = 0; j < length(UIDHEX) / 2; j++) p = p ", " substr(UIDHEX, j * 2 + 1, 2);
    plines[++count] = p;
    total += 2 + length(UIDHEX) / 2;
  }
  if (EXTRA58 == "1" && !seen58) { plines[++count] = "58, 01, 40"; total += 3; }
  printf "NXP_CORE_CONF={ 20, 02, %s, %s,\n", dec2hex(total + 1), dec2hex(count);
  for (k = 1; k <= count; k++) {
    printf "        %s%s\n", plines[k], (k < count ? "," : "");
  }
  print "        }";
}
BEGIN { inblk = 0; buf = ""; }
{
  if (!inblk && $0 ~ /^[ \t]*NXP_CORE_CONF[ \t]*=[ \t]*\{/) {
    inblk = 1;
    buf = $0;
    sub(/^[ \t]*NXP_CORE_CONF[ \t]*=[ \t]*\{/, "", buf);
    if (index($0, "}") > 0) { inblk = 0; emit_block(buf); next; }
    next;
  }
  if (inblk) {
    buf = buf "\n" $0;
    if (index($0, "}") > 0) { inblk = 0; emit_block(buf); next; }
    next;
  }
  print;
}
END { if (inblk) emit_block(buf); }
