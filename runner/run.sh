#!/bin/bash
set -eu
umask 022
# Only the broker and the backend can traverse /jobs. The JVM uses an unrelated UID.
low=(setpriv --reuid=65534 --regid=65534 --clear-groups --no-new-privs env -i PATH="$PATH" HOME=/work/classes)
run_limited() {
  local rc=0
  (ulimit -f 128; exec timeout -k 1 12 "${low[@]}" "$@") > /work/broker/log 2>&1 || rc=$?
  pkill -KILL -u 65534 || true
  return "$rc"
}
mkdir -m 700 /work/broker
while true; do
  for job in /jobs/*.ready; do
    [[ -d "$job" && ! -f "$job/output" ]] || continue
    [[ "$job" =~ ^/jobs/[0-9a-f-]{36}\.ready$ ]] || continue
    cd /work
    mkdir -m 755 src
    mkdir -m 777 classes
    cp -R "$job/input/." src/
    chmod -R a+rX src
    target=$(cat "$job/target")
    status=COMPILE_ERROR
    rc=0
    if run_limited javac -J-Xmx128m -J-XX:ActiveProcessorCount=1 -encoding UTF-8 -proc:none -cp /junit.jar -d classes src/*/*.java; then
      status=ERROR
      run_limited java -Djava.io.tmpdir=/work/classes -Xmx128m -XX:ActiveProcessorCount=1 -jar /junit.jar execute --disable-banner --disable-ansi-colors --fail-if-no-tests --details=tree --class-path classes --include-engine junit-jupiter --select-class "$target" || rc=$?
      if [[ $rc == 1 ]]; then status=FAIL; fi
      if [[ $rc == 0 ]] && grep -Eq '[1-9][0-9]* tests successful' broker/log; then status=PASS; fi
    else rc=$?; fi
    if [[ $rc == 124 || $rc == 137 ]]; then status=TIMEOUT; fi
    rm -rf -- /work/src /work/classes
    # Preserve the final JUnit counters even when stack traces or stdout are long.
    {
      echo "$status"
      if [[ $(stat -c %s broker/log) -gt 32000 ]]; then
        head -c 23000 broker/log
        printf '\n... [log truncated] ...\n'
        tail -c 8800 broker/log
      else
        cat broker/log
      fi
    } > "$job/output.tmp"
    mv "$job/output.tmp" "$job/output"
  done
  sleep .2
done
