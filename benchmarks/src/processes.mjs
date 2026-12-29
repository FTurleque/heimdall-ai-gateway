import { spawn, spawnSync } from 'node:child_process';
import { createWriteStream, existsSync, mkdirSync, readFileSync, readdirSync, statSync } from 'node:fs';
import { connect } from 'node:net';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { nvidiaSmi, windows, workDir } from './config.mjs';

/** Java 21 runtime: HEIMDALL_JAVA_HOME, then JAVA_HOME, then PATH. */
export function findJava() {
  const executable = (home) => join(home, 'bin', windows ? 'java.exe' : 'java');
  const homes = [process.env.HEIMDALL_JAVA_HOME, process.env.JAVA_HOME];
  for (const file of [...homes.filter(Boolean).map(executable).filter(existsSync), 'java']) {
    const version = spawnSync(file, ['-version'], { encoding: 'utf8' });
    if (/version "21[."]/.test(version.stderr ?? '')) return file;
  }
  throw new Error('Java 21 introuvable : définir HEIMDALL_JAVA_HOME');
}

const SYSTEM_VARIABLES = ['PATH', 'Path', 'SystemRoot', 'SystemDrive', 'TEMP', 'TMP', 'USERPROFILE', 'HOME', 'LOCALAPPDATA', 'APPDATA', 'ComSpec', 'PATHEXT', 'LANG', 'NUMBER_OF_PROCESSORS'];

/** Environment of a candidate: system variables only, so that no personal key is inherited. */
export function cleanEnvironment(extra = {}) {
  const kept = SYSTEM_VARIABLES.filter((name) => process.env[name]).map((name) => [name, process.env[name]]);
  return { ...Object.fromEntries(kept), NO_PROXY: '127.0.0.1,localhost', ...extra };
}

export const portOpen = (port) => new Promise((resolve) => {
  const socket = connect({ port, host: '127.0.0.1' });
  socket.once('connect', () => { socket.destroy(); resolve(true); });
  socket.once('error', () => resolve(false));
});

const resolvedExecutables = new Map();

/** Absolute path of an executable, resolved once, so that no child process is found through PATH lookups at spawn time. */
export function resolveExecutable(name) {
  if (!resolvedExecutables.has(name)) {
    const finder = windows ? join(process.env.SystemRoot ?? String.raw`C:\Windows`, 'System32', 'where.exe') : '/usr/bin/which';
    resolvedExecutables.set(name, spawnSync(finder, [name], { encoding: 'utf8' }).stdout.split(/\r?\n/)[0].trim());
  }
  return resolvedExecutables.get(name);
}

/** How a child process ended: its signal, else its exit code; null while it runs. A signal leaves the exit code null. */
export function endOf({ exitCode, signalCode }) {
  if (signalCode !== null) return `signal ${signalCode}`;
  return exitCode === null ? null : `code ${exitCode}`;
}

/** Starts a process owned by the bench, with its output kept in the ignored work directory. */
export async function startProcess({ id, file, args, env, port, ready, timeoutMs = 120_000 }) {
  if (await portOpen(port)) throw new Error(`Le port ${port} est déjà occupé : ${id} n'est pas démarré`);
  const cwd = join(workDir, 'cwd', id);
  mkdirSync(join(workDir, 'logs'), { recursive: true });
  mkdirSync(cwd, { recursive: true });
  const logFile = join(workDir, 'logs', `${id}.log`);
  // The log file keeps every run; the output of this run starts after what it already holds.
  const offset = existsSync(logFile) ? statSync(logFile).size : 0;
  const output = () => readFileSync(logFile).subarray(offset).toString('utf8');
  const log = createWriteStream(logFile, { flags: 'a' });
  const startedAt = performance.now();
  const child = spawn(file, args, { cwd, env: cleanEnvironment(env), stdio: ['ignore', 'pipe', 'pipe'], windowsHide: true, detached: !windows });
  child.stdout.pipe(log, { end: false });
  child.stderr.pipe(log, { end: false });
  let failure;
  child.once('error', (error) => { failure = error; });
  const url = `http://127.0.0.1:${port}`;
  const isReady = async () => {
    try {
      const response = await fetch(url + ready, { signal: AbortSignal.timeout(2000) });
      await response.arrayBuffer();
      return response.ok;
    } catch {
      // Nothing listens yet: the loop below asks again, and its limit names the process.
      return false;
    }
  };
  while (!(await isReady())) {
    const end = failure?.message ?? endOf(child);
    if (end !== null) {
      await stopTree(child, log);
      throw new Error(`${id} ne démarre pas (${end}), voir benchmarks/work/logs`);
    }
    if (performance.now() - startedAt > timeoutMs) {
      await stopTree(child, log);
      throw new Error(`${id} n'est pas prêt après ${timeoutMs} ms`);
    }
    await sleep(25);
  }
  return { id, pid: child.pid, url, logFile, output, cwd, demarrage_ms: performance.now() - startedAt, stop: () => stopTree(child, log) };
}

/** Longest wait for a process that was asked to stop. */
const STOP_TIMEOUT_MS = 10_000;

/** Stops only the tree of a process started by the bench. */
async function stopTree(child, log) {
  if (endOf(child) === null) {
    const exited = new Promise((resolve) => { child.once('exit', resolve); });
    if (windows) spawnSync(join(process.env.SystemRoot, 'System32', 'taskkill.exe'), ['/PID', String(child.pid), '/T', '/F'], { windowsHide: true });
    else process.kill(-child.pid, 'SIGTERM');
    // The timer is cancelled once the process has ended: it would keep Node.js alive until its term.
    const waiting = new AbortController();
    await Promise.race([exited, sleep(STOP_TIMEOUT_MS, undefined, { signal: waiting.signal })]);
    waiting.abort();
  }
  // The log is complete on disk before a caller reads it.
  if (!log.closed) await new Promise((resolve) => { log.once('close', resolve); log.end(); });
}

const WINDOWS_SAMPLER = `
$ErrorActionPreference='SilentlyContinue'
$root=[int]$env:BENCH_ROOT_PID; $i=0; $ids=@($root); $remote=''
while($true){
  if($i % 10 -eq 0){
    $all=Get-CimInstance Win32_Process -Property ProcessId,ParentProcessId
    $ids=@($root); $n=0
    while($n -ne $ids.Count){ $n=$ids.Count; $ids=@($ids + ($all | Where-Object { $ids -contains $_.ParentProcessId } | ForEach-Object { [int]$_.ProcessId }) | Select-Object -Unique) }
    $tcp=@(Get-NetTCPConnection)
    $remote=@($tcp | Where-Object { $ids -contains $_.OwningProcess -and $_.State -ne 'Listen' -and $_.RemoteAddress -notmatch '^(127\\.|::1$|0\\.0\\.0\\.0$|::$)' }).Count
  }
  $rss=0; $cpu=0
  Get-Process -Id $ids | ForEach-Object { $rss+=$_.WorkingSet64; $cpu+=$_.TotalProcessorTime.TotalMilliseconds }
  [Console]::Out.WriteLine("$rss $([math]::Round($cpu)) $remote")
  $i++; Start-Sleep -Milliseconds 500
}`;

function linuxSample(root) {
  const processes = readdirSync('/proc').filter((name) => /^\d+$/.test(name)).flatMap((pid) => {
    try {
      const fields = readFileSync(`/proc/${pid}/stat`, 'utf8').replace(/^.*\) /s, '').split(' ');
      return [{ pid: Number(pid), parent: Number(fields[1]), cpu: (Number(fields[11]) + Number(fields[12])) * 10, rss: Number(fields[21]) * 4096 }];
    } catch {
      // The process ended between the listing and the reading.
      return [];
    }
  });
  const ids = new Set([root]);
  for (let size = 0; size !== ids.size;) {
    size = ids.size;
    for (const { pid, parent } of processes) if (ids.has(parent)) ids.add(pid);
  }
  const tree = processes.filter(({ pid }) => ids.has(pid));
  const sum = (field) => tree.reduce((total, item) => total + item[field], 0);
  const sockets = spawnSync('/usr/bin/ss', ['-Htnp'], { encoding: 'utf8' });
  const owned = (line) => [...ids].some((pid) => line.includes(`pid=${pid},`));
  const loopback = (line) => /\s(127\.\S+|\[::1\]:\S+|\[::ffff:127\.\S+)\s+users/.test(line);
  const remote = sockets.status === 0 ? sockets.stdout.split('\n').filter((line) => owned(line) && !loopback(line)).length : null;
  return { rss: sum('rss'), cpu: sum('cpu'), remote };
}

/**
 * Samples resident memory, CPU and non-loopback connections of a process tree, plus the global GPU memory.
 * A value that cannot be read stays null.
 */
export function startSampler(pid) {
  const latest = { rss_mio: null, cpu_pct: null, vram_mio: null, externes: null };
  const children = [];
  let previous;
  const record = ({ rss, cpu, remote }) => {
    if (!rss) return;
    const now = performance.now();
    latest.rss_mio = rss / 1048576;
    if (previous) latest.cpu_pct = Math.max(0, ((cpu - previous.cpu) / (now - previous.now)) * 100);
    previous = { cpu, now };
    if (remote !== null) latest.externes = Math.max(latest.externes ?? 0, remote);
  };
  const lines = (file, args, env, handle) => {
    const child = spawn(file, args, { env, stdio: ['ignore', 'pipe', 'ignore'], windowsHide: true });
    child.on('error', () => {});
    let rest = '';
    child.stdout.on('data', (chunk) => {
      const parts = (rest + chunk).split(/\r?\n/);
      rest = parts.pop();
      for (const line of parts) handle(line);
    });
    children.push(child);
  };
  let timer;
  if (pid && windows) {
    lines(join(process.env.SystemRoot, 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe'), ['-NoProfile', '-NonInteractive', '-Command', WINDOWS_SAMPLER], { ...process.env, BENCH_ROOT_PID: String(pid) }, (line) => {
      const [rss, cpu, remote] = line.split(' ');
      record({ rss: Number(rss), cpu: Number(cpu), remote: remote ? Number(remote) : null });
    });
  } else if (pid) {
    timer = setInterval(() => record(linuxSample(pid)), 500);
  } else {
    // The witness adds no process: its additional memory and CPU are zero by construction.
    Object.assign(latest, { rss_mio: 0, cpu_pct: 0 });
  }
  lines(nvidiaSmi, ['--query-gpu=memory.used', '--format=csv,noheader,nounits', '-lms', '1000'], process.env, (line) => {
    if (/^\d+$/.test(line.trim())) latest.vram_mio = Number(line);
  });
  return {
    latest,
    ready: async () => { for (let i = 0; i < 100 && (latest.rss_mio === null || latest.cpu_pct === null); i += 1) await sleep(100); },
    stop: () => { clearInterval(timer); children.forEach((child) => child.kill()); },
  };
}
