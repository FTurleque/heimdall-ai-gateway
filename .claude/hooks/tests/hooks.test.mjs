// Tests of the Claude Code hooks: each rule has at least one case that blocks and one that lets the action through.
//   node --test ".claude/hooks/tests/*.test.mjs"
// Fake secrets and personal paths are assembled at run time so that this file holds none (verify `privacy`).
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import { adrStatus, h10State, repoRelative } from '../_common.mjs';
import { commitMessage, evaluateCommand, splitCommands } from '../rules-bash.mjs';
import { evaluateEdit, evaluatePostEdit } from '../rules-paths.mjs';

const HOOKS = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const ROOT = path.resolve(HOOKS, '..', '..');
const ADR = 'docs/architecture/adr';
const ACCEPTED = `${ADR}/ARCH-003-reprise-jusqu-a-m1.md`;
const PROPOSED = `${ADR}/DATA-001-compatibilite-vectorielle.md`;
const env = (extra = {}) => ({ ...extra });

const bash = (command, deps = {}, tool = 'Bash') => evaluateCommand({ tool_name: tool, tool_input: { command }, cwd: ROOT }, { branch: () => 'feat/x', environment: env(), ...deps });
const verdict = (result) => result?.decision ?? null;
const edit = (relative, input, environment = env()) => evaluateEdit({ tool_name: 'Edit', cwd: ROOT, tool_input: { file_path: path.join(ROOT, relative), ...input } }, { environment, root: ROOT });
const post = (relative, input) => evaluatePostEdit({ tool_name: 'Write', cwd: ROOT, tool_input: { file_path: path.join(ROOT, relative), ...input } }, { root: ROOT });
const statusLine = (relative) => /^\*\*Statut[^\n]*/m.exec(fs.readFileSync(path.join(ROOT, relative), 'utf8'))[0];

test('Bash: push to main is refused, push of a topic branch passes', () => {
  assert.equal(verdict(bash('git push origin main')), 'deny');
  assert.equal(verdict(bash('git push origin HEAD:refs/heads/main')), 'deny');
  assert.equal(verdict(bash('git push', { branch: () => 'main' })), 'deny');
  assert.equal(verdict(bash('git push origin HEAD', { branch: () => 'main' })), 'deny');
  assert.equal(bash('git push -u origin chore/configuration-ia'), null);
  assert.equal(bash('git push', { branch: () => 'feat/x' }), null);
});

test('Bash: forced push and --no-verify are refused', () => {
  assert.equal(verdict(bash('git push --force origin feat/x')), 'deny');
  assert.equal(verdict(bash('git push -f origin feat/x')), 'deny');
  assert.equal(verdict(bash('git push --force-with-lease origin feat/x')), 'ask');
  assert.equal(verdict(bash('git commit --no-verify -m "fix: x"')), 'deny');
  assert.equal(verdict(bash('git -C . commit -n -m "fix: x"')), 'deny');
});

test('Bash: a refused command hidden behind a wrapper, a chain or a shell is still judged', () => {
  assert.equal(verdict(bash('rtk git push origin main')), 'deny');
  assert.equal(verdict(bash('cd . && git push origin main')), 'deny');
  assert.equal(verdict(bash('bash -c "git push --force origin feat/x"')), 'deny');
  assert.equal(verdict(bash('git status; git push origin main', {}, 'PowerShell')), 'deny');
});

test('Bash: prose in a quoted message or a heredoc is not read as a command', () => {
  assert.equal(bash('git commit -m "docs: expliquer pourquoi git push origin main est refusé"'), null);
  const heredoc = 'git commit -m "$(cat <<\'EOF\'\ndocs(claude): décrire l\'usage\n\ngit push --force est refusé par le hook.\nEOF\n)"';
  assert.equal(bash(heredoc), null);
  const hereString = "git commit -m @'\ndocs(claude): décrire l'usage\n\ngit push --force\n'@";
  assert.equal(bash(hereString, {}, 'PowerShell'), null);
});

test('Bash: a commit message that is not a Conventional Commit is reported, a conventional one is not', () => {
  assert.match(bash('git commit -m "ajout des hooks"').context[0], /Conventional Commits/);
  assert.equal(bash('git commit -m "feat(claude): ajouter le superviseur"'), null);
  assert.equal(commitMessage('git commit -F message.txt'), null);
  assert.equal(commitMessage('git commit -m "$(cat <<\'EOF\'\nci: corriger\n\ncorps\nEOF\n)"'), 'ci: corriger');
});

test('Bash: openspec init is refused outside the global scope', () => {
  assert.equal(verdict(bash('openspec init --scope project')), 'deny');
  assert.equal(verdict(bash('openspec init --tools claude')), 'deny');
  assert.equal(verdict(bash('npm --prefix tools/foundation exec -- openspec init')), 'deny');
  assert.equal(verdict(bash('openspec init --tools claude --scope global')), 'ask');
  assert.equal(bash('openspec validate --all --strict'), null);
  assert.equal(verdict(bash('openspec archive resume-local')), 'ask');
});

test('Bash: an ADR cannot be deleted, moved or rewritten from the shell', () => {
  assert.equal(verdict(bash(`rm ${ACCEPTED}`)), 'deny');
  assert.equal(verdict(bash(`git rm ${PROPOSED}`)), 'deny');
  assert.equal(verdict(bash(`Remove-Item ${ADR}\\SEC-001-traitement-local-et-acces-distant.md`, {}, 'PowerShell')), 'deny');
  assert.equal(verdict(bash('powershell -NoProfile -Command "Remove-Item docs\\architecture\\adr\\SEC-001-x.md"')), 'deny');
  assert.equal(verdict(bash(`echo x > ${ACCEPTED}`)), 'deny');
  assert.equal(verdict(bash(`sed -i s/a/b/ ${PROPOSED}`)), 'deny');
  assert.equal(bash(`cat ${ACCEPTED} 2>&1`), null);
  assert.equal(bash(`grep -n Statut ${ADR}/*.md > /dev/null`), null);
  assert.equal(bash(`cp ${ACCEPTED} copie.md`), null);
  assert.equal(bash(`sed -n 1,5p ${ACCEPTED}`), null);
  assert.equal(bash(`rm ${ACCEPTED}`, { environment: { HEIMDALL_ADR_DECISION: 'ARCH-003' } }), null);
});

test('Bash: calls to a paid API are refused, other remote hosts are confirmed, loopback passes', () => {
  assert.equal(verdict(bash('curl https://api.openai.com/v1/chat/completions')), 'deny');
  assert.equal(verdict(bash('Invoke-RestMethod https://api.anthropic.com/v1/messages', {}, 'PowerShell')), 'deny');
  assert.equal(verdict(bash('curl https://example.net/page')), 'ask');
  assert.equal(bash('curl http://127.0.0.1:11434/api/tags'), null);
  assert.equal(bash('curl -s http://localhost:8080/q/health'), null);
  assert.equal(bash('curl http://[::1]:8080/q/health'), null);
});

test('Bash: destructive Git commands are confirmed, GitHub merge bypass is refused', () => {
  assert.equal(verdict(bash('git reset --hard HEAD~1')), 'ask');
  assert.equal(verdict(bash('git clean -fd')), 'ask');
  assert.equal(verdict(bash('git restore .')), 'ask');
  assert.equal(verdict(bash('gh pr merge 12 --admin --squash')), 'deny');
  assert.equal(verdict(bash('gh api -X DELETE repos/o/r/git/refs/heads/x')), 'ask');
  assert.equal(bash('gh pr checks 12'), null);
  assert.equal(bash('git status --short'), null);
});

// Names of secret files are assembled at run time; no such file is read or written.
const DOTENV = ['.', 'env'].join('');
const PEM = ['cle', 'pem'].join('.');
const powershell = (command) => bash(command, {}, 'PowerShell');
/** Asserts the decision of each command, naming the command that fails. */
function expectAll(decision, judge, commands) {
  for (const command of commands) assert.equal(judge(command)?.decision ?? null, decision, command);
}

test('Shell: writing, moving or deleting a secret file is refused, its example passes', () => {
  expectAll('deny', bash, [
    `echo a > ${DOTENV}`, `echo a>${DOTENV}`, `echo a >> ./${DOTENV}`, `echo a >| ${DOTENV}`, `echo a &> ${DOTENV}`,
    `cat > ${DOTENV} <<'EOF'\na=b\nEOF`, `echo a | tee -a ${DOTENV}.local`, `sed -i s/a/b/ ${DOTENV}`, `rm -f ${DOTENV}`,
    `rm ${DOTENV}*`, `mv ${PEM} ailleurs`, `cp ${DOTENV}.example ${DOTENV}`, `cp ${DOTENV} copie.txt`, `rm certs/*.key`,
    'rm a.p12', 'rm a.pfx', 'rm a.jks', `dd if=x of=${DOTENV}`, `touch ${DOTENV}`, `git rm ${DOTENV}`, `(rm ${DOTENV})`,
    `for f in a; do rm ${DOTENV}; done`, `cmd /c del ${DOTENV}`, `curl -o ${DOTENV} http://127.0.0.1:8080/x`,
    `bash -c "rm ${DOTENV}"`, `git diff --output=${DOTENV}`,
  ]);
  expectAll('deny', powershell, [
    `Set-Content ${DOTENV} 'a'`, `Set-Content -Path .\\${DOTENV} -Value a`, `'a' | Out-File -FilePath:${DOTENV}`,
    `Remove-Item docs.txt,${DOTENV}`, `Move-Item ${PEM} ailleurs`, `New-Item ${DOTENV}`, `'a' > ${DOTENV}`, `& Remove-Item ${DOTENV}`,
  ]);
  expectAll(null, bash, [
    `echo a > ${DOTENV}.example`, `rm ${DOTENV}.example`, `echo "a > ${DOTENV}"`, `git commit -m "docs: décrire ${DOTENV}"`,
    'echo a > environnement.txt', 'rm monkey.txt', 'npm test 2>&1 > /dev/null',
  ]);
  expectAll(null, powershell, [`Set-Content notes.txt '${DOTENV}'`, `Set-Content -Path notes.txt -Value ${DOTENV}`, `Set-Content ${DOTENV}.example a`]);
});

test('Shell: reading a secret file is refused, reading its example passes', () => {
  expectAll('deny', bash, [`cat ${DOTENV}`, `cat ./${DOTENV} | wc -l`, `type ${PEM}`, `head -n 1 ${DOTENV}`, `tail ${DOTENV}.local`,
    `less ${DOTENV}`, `cat < ${DOTENV}`, `rtk read ${DOTENV}`, `cat ${DOTENV}*`, `sed -n 1p ${DOTENV}`]);
  expectAll('deny', powershell, [`Get-Content ${DOTENV}`, `gc -Path .\\${DOTENV}`, `type ${DOTENV}`, `$a = Get-Content ${DOTENV}`, `(Get-Content ${DOTENV}) -join ','`]);
  expectAll('deny', bash, [`curl -d @${DOTENV} localhost:8080`, `curl -F "f=@${DOTENV};type=text/plain" localhost:8080`, `curl -T ${PEM} localhost:8080`]);
  expectAll(null, bash, ['curl -d "adresse=a@b.key" localhost:8080', `cat ${DOTENV}.example`, 'cat README.md', 'head -n 1 docs/environnement.md', `ls ${DOTENV}`]);
  expectAll(null, powershell, [`Get-Content ${DOTENV}.example`, 'Get-Content README.md']);
});

test('Shell: a refusal names the path and never the written content', () => {
  const { reason } = powershell(`Set-Content ${DOTENV} 'valeur-fictive'`);
  assert.ok(reason.includes(DOTENV));
  assert.doesNotMatch(reason, /valeur-fictive/);
});

test('Shell: writing to the hooks or the settings is confirmed, reading them passes', () => {
  expectAll('ask', bash, [
    'echo {} > .claude/settings.json', 'echo {} >> .claude/settings.local.json', 'sed -i s/a/b/ .claude/hooks/rules-bash.mjs',
    'rm .claude/hooks/guard-bash.mjs', 'rm -rf .claude/hooks', 'rm -rf .claude', 'rm .claude/settings*', 'mv .claude/hooks ailleurs',
    'cp x.json .claude/settings.json', 'cp settings.json .claude/', 'tee .claude/agents/../hooks/x.mjs', 'git restore .claude/hooks/rules-bash.mjs',
    'git checkout main -- .claude/settings.json', 'rm "$CLAUDE_PROJECT_DIR/.claude/hooks/x.mjs"',
  ]);
  expectAll('ask', powershell, [
    "Set-Content .claude\\settings.json '{}'", 'Remove-Item -Recurse .claude\\hooks', "'{}' > .claude/settings.json",
    'Copy-Item x.json .claude\\settings.json -ErrorAction Stop', 'Copy-Item -Path x.json -Destination .claude\\hooks\\x.mjs',
  ]);
  const inside = evaluateCommand({ tool_name: 'Bash', tool_input: { command: 'rm guard-bash.mjs' }, cwd: HOOKS }, { branch: () => 'feat/x', environment: env() });
  assert.equal(verdict(inside), 'ask');
  expectAll(null, bash, [
    'cat .claude/settings.json', 'cat .claude/hooks/rules-bash.mjs 2>/dev/null', 'cp .claude/hooks/rules-bash.mjs copie.mjs', 'sed -n 1,5p .claude/hooks/rules-bash.mjs',
    'node --test ".claude/hooks/tests/*.test.mjs"', 'echo a > .claude/agents/x.md', 'rm .claude/worktrees/x/notes.md', 'git diff .claude/hooks',
  ]);
  expectAll(null, powershell, ['Get-Content .claude\\settings.json', 'Copy-Item .claude\\settings.json copie.json']);
});

test('Shell: a host without a scheme is judged like an address', () => {
  expectAll('ask', bash, ['curl exemple.org', 'curl -sSLo page.html exemple.org/page', 'wget -O page.html exemple.org', 'curl --url exemple.org',
    'curl -x mandataire.exemple.org http://127.0.0.1:8080', 'http GET exemple.org', 'curl 127.0.0.1.exemple.org', 'curl ftp://exemple.org/x']);
  expectAll('ask', powershell, ['Invoke-WebRequest exemple.org', 'irm -Method Post -Uri exemple.org', 'iwr -UseBasicParsing exemple.org']);
  expectAll('deny', bash, ['curl api.openai.com/v1/models', 'wget api.mistral.ai']);
  expectAll('deny', powershell, ['irm -Uri api.anthropic.com/v1/messages']);
  expectAll(null, bash, ['curl localhost:8080/q/health', 'curl -s -o page.html -H "Accept: text/html" -X POST -d a=b 127.0.0.1:8080', 'curl "[::1]:8080"',
    'wget -O page.html localhost:8080', 'http :8080/q/health', 'http POST localhost:8080 a=b', 'curl -sf localhost:8080 2>erreurs.txt', 'curl --version']);
  expectAll(null, powershell, ['Invoke-WebRequest localhost:8080', "irm -Method Post -Uri localhost:8080 -Body 'a.b'", "irm -Headers @{ a = 'b' } localhost:8080"]);
});

test('Shell: inline code and nc are confirmed, a script passes', () => {
  for (const judge of [bash, powershell]) {
    expectAll('ask', judge, ['node -e "1"', 'node --eval "1"', 'node -p 1', 'node --input-type=module -e "1"', 'python -c "1"', 'python3 -Ic "1"', 'py -3 -c "1"', 'nc exemple.org 80', 'ncat -l 8080']);
    expectAll(null, judge, ['node script.mjs -e', 'node --test "a/*.test.mjs"', 'python script.py -c', 'python -m pytest -c x.ini', 'echo nc', 'rsync --version']);
  }
});

test('Shell: the text of eval is judged as a command', () => {
  expectAll('deny', bash, ['eval "git push --force origin feat/x"', 'eval git push origin main', `eval 'cat ${DOTENV}'`]);
  expectAll('deny', powershell, ["Invoke-Expression 'git push origin main'", `iex "Get-Content ${DOTENV}"`]);
  expectAll(null, bash, ['eval "git status"', 'eval "$(ssh-agent -s)"']);
  expectAll(null, powershell, ["iex 'git status'"]);
});

test('Shell: gh api fields without a method are a POST, gh pr checkout is confirmed', () => {
  for (const judge of [bash, powershell]) {
    expectAll('ask', judge, ['gh api repos/o/r/issues -f title=x', 'gh api repos/o/r/issues -Fa=1', 'gh api repos/o/r/issues --field a=1', 'gh api repos/o/r/issues --raw-field=a=1',
      'gh api repos/o/r/issues --input corps.json', 'gh pr checkout 12', 'gh -R o/r pr checkout 12', 'gh co 12']);
    expectAll(null, judge, ['gh api repos/o/r/issues', 'gh api -X GET search/issues -f q=x', 'gh api --method=GET search/issues -f q=x', 'gh pr diff 12', 'gh pr view 12']);
  }
});

test('Shell: --output of git diff, log and show is confirmed, the other options pass', () => {
  for (const judge of [bash, powershell]) {
    expectAll('ask', judge, ['git diff --output=x.patch', 'git log -p --output x.patch', 'git -C . show HEAD --output=x.patch']);
    expectAll(null, judge, ['git diff --stat', 'git log --oneline -5', 'git show HEAD', 'git diff --output-indicator-new=+']);
  }
});

test('Shell: a sed script and the values of -Value or -Exclude are not paths', () => {
  expectAll(null, bash, ["sed 's/.*//' README.md", "ls | sed 's/.*\\///'", `sed -i 's/foo/${DOTENV}/' README.md`, "sed -n -e 's/a/.*/' f.txt",
    `cp -r . copie --exclude=${DOTENV}`]);
  expectAll('deny', bash, [`sed -n -e 's/a/b/' ${DOTENV}`, `sed --in-place 's/a/b/' ${DOTENV}`]);
  expectAll(null, powershell, [`New-Item -ItemType File -Path notes.txt -Value "${DOTENV}"`, "New-Item notes.txt -Value '.claude/settings.json'",
    `Copy-Item src dst -Recurse -Exclude ${DOTENV}`, 'Copy-Item src dst -Exclude a.key, b.key', `Remove-Item out\\* -Recurse -Exclude:${DOTENV}`]);
  expectAll('deny', powershell, [`New-Item -Value a -Path ${DOTENV}`, `Remove-Item -Exclude a ${DOTENV}`]);
});

test('Shell: a line continuation, a wrapper or a grouped option does not hide a command', () => {
  expectAll('ask', bash, ['node \\\n -e "1"', 'gh pr \\\n checkout 3', 'git \\\n diff --output=x.patch', 'cp x.json .claude/settings.json \\\n',
    'timeout 5 node -e "1"', 'timeout -k 1 30 curl exemple.org', 'winpty python -c "1"', 'env -i A=b node -e "1"', 'timeout 60 gh pr checkout 3']);
  expectAll('ask', powershell, ['node `\n -e "1"', 'Copy-Item x.json `\r\n .claude\\settings.json']);
  expectAll('deny', bash, ['git \\\n push --force origin feat/x', `timeout 5 cat ${DOTENV}`, `nice -n 5 rm ${DOTENV}`, `sudo -u x cat ${DOTENV}`,
    `find . -name x -exec cat ${DOTENV} \\;`, 'timeout 60 git push origin main', `bash -lc "cat ${DOTENV}"`, `printf $'it\\'s'; cat ${DOTENV}`]);
  expectAll(null, bash, ['node \\\n script.mjs', 'timeout 60 git status', 'env A=b node script.mjs', 'find . -name "*.md" -exec head -n 1 {} \\;', "printf $'a\\n'"]);
  expectAll(null, powershell, ['node `\n script.mjs']);
});

test('Shell: git -C, download directories and Tee-Object reach the protected paths', () => {
  expectAll('ask', bash, ['git -C .claude restore hooks', 'git -C .claude/hooks rm guard-bash.mjs', 'curl --output-dir .claude/hooks -O http://127.0.0.1/x.mjs',
    'wget -P .claude/hooks http://127.0.0.1/x.mjs']);
  expectAll('deny', bash, [`curl -sO http://127.0.0.1:8080/${DOTENV}`, `git -C . rm ${PROPOSED}`]);
  expectAll('ask', powershell, ["'a' | Tee-Object .claude\\settings.json"]);
  expectAll('deny', powershell, [`'a' | Tee-Object -FilePath ${DOTENV}`]);
  expectAll(null, bash, ['git -C docs restore README.md', 'curl -O http://127.0.0.1:8080/x.json', 'wget -P sortie http://127.0.0.1/x.json']);
  expectAll(null, powershell, ["'a' | Tee-Object sortie.txt"]);
});

test('Shell: options that take a value hide neither inline code nor a local host', () => {
  expectAll('ask', bash, ['node --input-type module -e "1"', 'node --max-old-space-size 4096 -e "1"']);
  expectAll(null, bash, ['node --import ./x.mjs script.mjs', 'curl -sI --hsts h.txt http://127.0.0.1:8080', 'curl --etag-save etag.txt localhost:8080']);
});

test('Shell: an unreadable push pattern does not cancel the refusal of another command', () => {
  assert.equal(verdict(bash(`cat ${DOTENV}; git push origin 'a['`)), 'deny');
  assert.equal(bash("git push origin 'a['"), null);
});

test('splitCommands: separators, quotes and comments', () => {
  assert.deepEqual(splitCommands('echo a>b 2>&1; cat <c'), [['echo', 'a'], ['cat']]);
  assert.deepEqual(splitCommands('git add . && git commit -m "a b"; echo ok | cat # git push'), [['git', 'add', '.'], ['git', 'commit', '-m', 'a b'], ['echo', 'ok'], ['cat']]);
  assert.deepEqual(splitCommands("echo 'l''ADR'", true), [['echo', "l'ADR"]]);
});

test('Edit: rewriting an accepted ADR asks the owner, unless the owner decision is set', () => {
  const old_string = statusLine(ACCEPTED);
  assert.equal(verdict(edit(ACCEPTED, { old_string, new_string: `${old_string} Précision.` })), 'ask');
  assert.equal(verdict(evaluateEdit({ tool_name: 'Write', cwd: ROOT, tool_input: { file_path: path.join(ROOT, ACCEPTED), content: 'x' } }, { environment: env(), root: ROOT })), 'ask');
  assert.equal(edit(ACCEPTED, { old_string, new_string: `${old_string} Précision.` }, { HEIMDALL_ADR_DECISION: 'arch-003' }), null);
});

test('Edit: a proposed ADR can be edited, but accepting it asks the owner', () => {
  const old_string = statusLine(PROPOSED);
  assert.equal(edit(PROPOSED, { old_string, new_string: `${old_string} Complément.` }), null);
  const accepted = old_string.replace('Proposé', 'Accepté');
  assert.equal(verdict(edit(PROPOSED, { old_string, new_string: accepted })), 'ask');
  assert.equal(edit(PROPOSED, { old_string, new_string: accepted }, { HEIMDALL_ADR_DECISION: 'DATA-001' }), null);
  const created = evaluateEdit({ tool_name: 'Write', cwd: ROOT, tool_input: { file_path: path.join(ROOT, ADR, 'ARCH-099-essai.md'), content: '**Statut : Accepté (2026-12-15).**' } }, { environment: env(), root: ROOT });
  assert.equal(verdict(created), 'ask');
  const draft = evaluateEdit({ tool_name: 'Write', cwd: ROOT, tool_input: { file_path: path.join(ROOT, ADR, 'ARCH-099-essai.md'), content: '**Statut : Proposé (2026-12-15).**' } }, { environment: env(), root: ROOT });
  assert.equal(draft, null);
});

test('Edit: secrets, generated output, personal paths and provider tokens are refused', () => {
  assert.equal(verdict(edit('.env', { old_string: 'a', new_string: 'b' })), 'deny');
  assert.equal(edit('.env.example', { old_string: 'a', new_string: 'b' }), null);
  assert.equal(verdict(edit('prototypes/quarkus-gateway/target/classes/x.class', { old_string: 'a', new_string: 'b' })), 'deny');
  const personalPath = ['C', ':\\', 'Users', '\\', 'someone', '\\notes'].join('');
  assert.equal(verdict(edit('docs/etude/notes.md', { old_string: 'a', new_string: personalPath })), 'deny');
  assert.equal(edit('docs/etude/notes.md', { old_string: 'a', new_string: 'C:\\Users\\<nom>\\notes' }), null);
  const token = `gh${'p'}_${'a'.repeat(36)}`;
  assert.equal(verdict(edit('docs/etude/notes.md', { old_string: 'a', new_string: `jeton ${token}` })), 'deny');
  assert.equal(edit('docs/etude/notes.md', { old_string: 'a', new_string: 'jeton <jeton>' }), null);
});

test('Edit: archived changes and the assistants\' own configuration need a confirmation', () => {
  assert.equal(verdict(edit('openspec/changes/archive/2026-12-14-m0-evaluation-passerelles/tasks.md', { old_string: 'a', new_string: 'b' })), 'ask');
  assert.equal(verdict(edit('.claude/settings.json', { old_string: 'a', new_string: 'b' })), 'ask');
  assert.equal(verdict(edit('.claude/hooks/rules-bash.mjs', { old_string: 'a', new_string: 'b' })), 'ask');
  assert.equal(edit('.claude/agents/heimdall-developpeur.md', { old_string: 'a', new_string: 'b' }), null);
  assert.equal(edit('README.md', { old_string: 'a', new_string: 'b' }), null);
});

test('Edit: an ADR of a linked worktree is compared with its own content', (t) => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'heimdall-hooks-'));
  t.after(() => fs.rmSync(root, { recursive: true, force: true }));
  const file = path.join(root, '.claude/worktrees/x', ADR, 'ARCH-099-essai.md');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const change = (old_string, new_string) => evaluateEdit({ tool_name: 'Edit', cwd: root, tool_input: { file_path: file, old_string, new_string } }, { environment: env(), root });
  fs.writeFileSync(file, '**Statut : Proposé (2026-12-25).** Texte.');
  assert.equal(verdict(change('Proposé', 'Accepté')), 'ask');
  assert.equal(change('Texte', 'Autre'), null);
  fs.writeFileSync(file, '**Statut : Accepté (2026-12-25).** Texte.');
  assert.equal(verdict(change('Texte', 'Autre')), 'ask');
});

const CAMPAIGNS = 'docs/project/sprints/campaigns';

test('Edit: writing the approval of a campaign asks the owner, a draft passes', (t) => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'heimdall-hooks-'));
  t.after(() => fs.rmSync(root, { recursive: true, force: true }));
  for (const base of ['', '.claude/worktrees/fury-x']) {
    const file = path.join(root, base, CAMPAIGNS, 'x.json');
    const judge = (input) => evaluateEdit({ tool_name: 'Edit', cwd: root, tool_input: { file_path: file, ...input } }, { environment: env(), root });
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, '{"campaign": "x", "approved": false}');
    assert.equal(verdict(judge({ content: '{"approved": true}' })), 'ask');
    assert.equal(judge({ content: '{"approved": false, "decisions": {"accord": "approved: true"}}' }), null);
    assert.equal(judge({ content: '{"campaign": "x"}' }), null);
    assert.equal(verdict(judge({ old_string: 'false', new_string: 'true' })), 'ask');
    assert.equal(judge({ old_string: '"x"', new_string: '"y"' }), null);
    assert.equal(verdict(judge({ old_string: 'absent', new_string: '"approved": true' })), 'ask');
    assert.equal(verdict(judge({ content: '{"approved": true,' })), 'ask');
    fs.writeFileSync(file, '{"approved": false,\r\n  "delivery": "merge"}');
    assert.equal(verdict(judge({ old_string: 'false,\n  "delivery"', new_string: 'true,\n  "delivery"' })), 'ask');
  }
  assert.equal(edit('docs/project/sprints/x.json', { content: '{"approved": true}' }), null);
});

/** A temporary checkout whose campaign `x` is approved in its worktree. */
function approvedCampaign(t, folder = 'fury-x', plan = {}) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'heimdall-hooks-'));
  t.after(() => fs.rmSync(root, { recursive: true, force: true }));
  const tree = path.join(root, '.claude/worktrees', folder);
  const manifest = path.join(tree, CAMPAIGNS, 'x.json');
  fs.mkdirSync(path.dirname(manifest), { recursive: true });
  fs.mkdirSync(path.join(tree, ADR), { recursive: true });
  const content = { campaign: 'x', approved: true, delivery: 'merge', authorized_files: [`${ADR}/ARCH-099-essai.md`, '.claude/settings.json'], sprints: [{ id: 's', changes: [{ id: 'prevu' }] }], ...plan };
  fs.writeFileSync(manifest, JSON.stringify(content));
  const change = (relative, input) => evaluateEdit({ tool_name: 'Edit', cwd: root, tool_input: { file_path: path.join(tree, relative), ...input } }, { environment: env(), root });
  return { root, tree, change };
}

test('Edit: an approved campaign opens the ADR it lists, in its own worktrees only', (t) => {
  const accept = { content: '**Statut : Accepté (2026-12-26).** Texte.' };
  const listed = `${ADR}/ARCH-099-essai.md`;
  for (const folder of ['fury-x', 'fury-x-c2']) assert.equal(approvedCampaign(t, folder).change(listed, accept), null, folder);
  const { root, change } = approvedCampaign(t);
  assert.equal(verdict(change(`${ADR}/ARCH-098-autre.md`, accept)), 'ask');
  assert.equal(verdict(change('.claude/settings.json', { content: '{}' })), 'ask');
  assert.equal(verdict(evaluateEdit({ tool_name: 'Write', cwd: root, tool_input: { file_path: path.join(root, listed), ...accept } }, { environment: env(), root })), 'ask');
  for (const [folder, plan] of [['fury-y', {}], ['fury-x', { approved: false }], ['fury-x', { authorized_files: undefined }], ['autre', {}]]) {
    assert.equal(verdict(approvedCampaign(t, folder, plan).change(listed, accept)), 'ask', folder);
  }
});

test('Edit: the approval to confirm names the protected files it opens', (t) => {
  const { change } = approvedCampaign(t);
  const result = change(`${CAMPAIGNS}/x.json`, { content: JSON.stringify({ approved: true, authorized_files: [`${ADR}/ARCH-099-essai.md`] }) });
  assert.equal(verdict(result), 'ask');
  assert.match(result.reason, /ARCH-099-essai\.md/);
});

test('Shell: archiving a change passes in the worktree of the approved campaign that delivers it', (t) => {
  const judge = (tree, root, command) => {
    const previous = process.env.CLAUDE_PROJECT_DIR;
    process.env.CLAUDE_PROJECT_DIR = root;
    try { return verdict(evaluateCommand({ tool_name: 'Bash', tool_input: { command }, cwd: root }, { branch: () => 'fury/x', environment: env() })); } finally {
      if (previous === undefined) delete process.env.CLAUDE_PROJECT_DIR; else process.env.CLAUDE_PROJECT_DIR = previous;
    }
  };
  const { root, tree } = approvedCampaign(t);
  const enter = `cd "${tree.replace(/\\/g, '/')}"`;
  assert.equal(judge(tree, root, `(${enter} && openspec archive prevu --yes)`), null);
  assert.equal(judge(tree, root, `${enter} && openspec archive autre --yes`), 'ask');
  assert.equal(judge(tree, root, 'openspec archive prevu --yes'), 'ask');
  assert.equal(judge(tree, root, `${enter} && openspec archive`), 'ask');
  const local = approvedCampaign(t, 'fury-x', { delivery: 'local' });
  assert.equal(judge(local.tree, local.root, `cd "${local.tree.replace(/\\/g, '/')}" && openspec archive prevu --yes`), 'ask');
});

test('Shell: writing a campaign manifest is confirmed, copying a confirmed one passes', () => {
  const manifest = `${CAMPAIGNS}/x.json`;
  const worktree = '.claude/worktrees/fury-x-s1';
  expectAll('ask', bash, [`echo {} > ${manifest}`, `sed -i s/false/true/ ${manifest}`, `echo {} | tee ${manifest}`, `cp x.json ${manifest}`,
    `cp x.json ${CAMPAIGNS}/`, `cp -t ${CAMPAIGNS} x.json`, `mv x.json ${worktree}/${manifest}`, `cp ${manifest} x.json ${worktree}/${CAMPAIGNS}/`,
    `cp "${path.join(os.tmpdir(), manifest)}" ${manifest}`, `git mv x.json ${manifest}`, `git -C docs/project/sprints mv x.json campaigns/`,
    `cd docs/project && echo {} > sprints/campaigns/x.json`, `(cd ${worktree} && cp x.json ${CAMPAIGNS}/)`, `git show HEAD:${manifest} > ${manifest}`, `cat ${manifest} > ${worktree}/${manifest}`,
    `curl -o ${manifest} http://127.0.0.1:8080/x`]);
  expectAll('ask', powershell, [`Set-Content ${manifest} '{}'`, `'{}' | Out-File ${manifest}`, `Copy-Item x.json -Destination ${manifest}`, `Move-Item x.json ${manifest}`]);
  expectAll(null, bash, [`cp ${manifest} ${worktree}/${manifest}`, `cp ${worktree}/${manifest} ${CAMPAIGNS}/`, `cp "${path.join(ROOT, manifest)}" ${worktree}/${manifest}`,
    `(cd ${worktree} && mkdir -p ${CAMPAIGNS} && cp ../fury-x/${manifest} ${CAMPAIGNS}/)`, `cd ${worktree} && cd docs && cp ../../fury-x/${manifest} project/sprints/campaigns/`,
    `cp "${ROOT.replace(/^([A-Za-z]):/, (_, drive) => `/${drive.toLowerCase()}`).replace(/\\/g, '/')}/${manifest}" ${worktree}/${manifest}`,
    `cat ${manifest}`, `cp ${manifest} copie.json`, `rm ${manifest}`, `git rm ${manifest}`, `git mv ${manifest} ${CAMPAIGNS}/y.json`, `git restore ${manifest}`, `git checkout main -- ${manifest}`, 'echo a > docs/project/sprints/README.md']);
  expectAll(null, powershell, [`Copy-Item ${manifest} ${worktree}\\docs\\project\\sprints\\campaigns\\x.json`, `Get-Content ${manifest}`, `Remove-Item ${manifest}`,
    `New-Item -ItemType Directory -Force ${worktree}\\docs\\project\\sprints\\campaigns`, `Set-Location ${worktree}; Copy-Item ../fury-x/${manifest} ${CAMPAIGNS}`]);
});

test('PostToolUse: reminders for ADR, architecture files, gates, remote hosts and secrets', () => {
  assert.match(post(PROPOSED, { content: 'x' }).join('\n'), /09-decisions\.md/);
  assert.match(post('prototypes/quarkus-gateway/pom.xml', { content: '<project/>' }).join('\n'), /04-strategie-solution/);
  assert.match(post('docs/api/heimdall.yaml', { content: 'openapi: 3.1.0' }).join('\n'), /contrat d'API/);
  const state = h10State(ROOT);
  const m2 = post('prototypes/quarkus-gateway/src/main/java/x/Embeddings.java', { content: 'class Embeddings { /* pgvector */ }' }).join('\n');
  if (state.state === 'closed') assert.doesNotMatch(m2, /Marqueur M2/); else assert.match(m2, /Marqueur M2/);
  assert.match(post('prototypes/quarkus-gateway/src/main/java/x/Budget.java', { content: 'class Budget { /* tarif */ }' }).join('\n'), /Marqueur M3/);
  assert.match(post('prototypes/quarkus-gateway/src/main/resources/application.properties', { content: 'engine.url=https://llm.example.net/v1' }).join('\n'), /Hôte non local/);
  assert.doesNotMatch(post('prototypes/quarkus-gateway/src/main/resources/application.properties', { content: 'engine.url=http://127.0.0.1:11434' }).join('\n'), /Hôte non local/);
  assert.match(post('docs/etude/notes.md', { content: 'api_key = "abcdefghijklmnopqrstuv"' }).join('\n'), /secret/);
  assert.deepEqual(post('docs/etude/notes.md', { content: 'rien à signaler' }), []);
  assert.match(post('.claude/hooks/rules-bash.mjs', { content: '//' }).join('\n'), /node --test/);
});

test('Helpers: ADR status, relative paths, H-10 state', () => {
  assert.equal(adrStatus('**Statut : Remplacé (2026-12-14).** Accepté le'), 'Remplacé');
  assert.equal(adrStatus('rien'), null);
  assert.equal(repoRelative(path.join(ROOT, '.claude', 'worktrees', 'autre', 'docs', 'a.md'), '', ROOT), 'docs/a.md');
  assert.equal(repoRelative(path.join(ROOT, '..', 'ailleurs.md'), '', ROOT), null);
  assert.equal(h10State(path.join(ROOT, 'inexistant')).state, 'unknown');
});

test('Status page: the hook reads the H-10 state of the repository, and a page without its row is unknown', (t) => {
  const { state, text } = h10State(ROOT);
  assert.notEqual(state, 'unknown', `docs/project/STATUS.md : ${text}. Rétablir la ligne H-10 du tableau ou adapter h10State.`);
  const copy = fs.mkdtempSync(path.join(os.tmpdir(), 'heimdall-hooks-'));
  t.after(() => fs.rmSync(copy, { recursive: true, force: true }));
  fs.mkdirSync(path.join(copy, 'docs/project'), { recursive: true });
  const page = fs.readFileSync(path.join(ROOT, 'docs/project/STATUS.md'), 'utf8');
  const withoutRow = page.split('\n').filter((line) => !/^\|[^|]*H-10/.test(line)).join('\n');
  fs.writeFileSync(path.join(copy, 'docs/project/STATUS.md'), withoutRow);
  assert.equal(h10State(copy).state, 'unknown');
});

function runHook(script, event, environment = {}) {
  return spawnSync(process.execPath, [path.join(HOOKS, script)], {
    input: typeof event === 'string' ? event : JSON.stringify(event), encoding: 'utf8',
    env: { ...process.env, HEIMDALL_ADR_DECISION: '', ...environment, CLAUDE_PROJECT_DIR: ROOT },
  });
}

test('Protocol: a refusal is a PreToolUse JSON on stdout with exit code 0', () => {
  const result = runHook('guard-bash.mjs', { tool_name: 'Bash', cwd: ROOT, tool_input: { command: 'git push --force origin feat/x' } });
  assert.equal(result.status, 0);
  const output = JSON.parse(result.stdout).hookSpecificOutput;
  assert.equal(output.hookEventName, 'PreToolUse');
  assert.equal(output.permissionDecision, 'deny');
  assert.match(output.permissionDecisionReason, /forcé/);
});

test('Protocol: an allowed action prints nothing, an unreadable input lets the action through', () => {
  const allowed = runHook('guard-bash.mjs', { tool_name: 'Bash', cwd: ROOT, tool_input: { command: 'git status' } });
  assert.deepEqual([allowed.status, allowed.stdout], [0, '']);
  const garbled = runHook('guard-paths.mjs', '{pas du json');
  assert.deepEqual([garbled.status, garbled.stdout], [0, '']);
  const edit = runHook('guard-paths.mjs', { tool_name: 'Edit', cwd: ROOT, tool_input: { file_path: path.join(ROOT, ACCEPTED), old_string: 'a', new_string: 'b' } });
  assert.equal(JSON.parse(edit.stdout).hookSpecificOutput.permissionDecision, 'ask');
});

test('Protocol: the session briefing and the post-edit reminder are additional context', () => {
  const start = JSON.parse(runHook('session-start.mjs', { hook_event_name: 'SessionStart' }).stdout).hookSpecificOutput;
  assert.equal(start.hookEventName, 'SessionStart');
  assert.match(start.additionalContext, /H-10/);
  const reminder = JSON.parse(runHook('post-edit.mjs', { tool_name: 'Write', cwd: ROOT, tool_input: { file_path: path.join(ROOT, PROPOSED), content: 'x' } }).stdout).hookSpecificOutput;
  assert.equal(reminder.hookEventName, 'PostToolUse');
  assert.match(reminder.additionalContext, /09-decisions/);
});
