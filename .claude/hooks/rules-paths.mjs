// Rules of the edit guard (PreToolUse) and of the post-edit reminders (PostToolUse).
//
// Refuses: writing a secret file, writing into generated output, personal paths and provider tokens in the
// written text.
// Asks: an edit that rewrites an ADR whose decision is frozen (Accepté, Rejeté, Remplacé, Déprécié) or that
// declares a status `Accepté` (the owner's decision for an ADR is the identifier listed in
// `HEIMDALL_ADR_DECISION`, set in the untracked `.claude/settings.local.json`, or the path of the ADR listed in
// `authorized_files` of the approved FURY campaign of the worktree; both remove the question),
// editing archived OpenSpec changes and the assistants' own security configuration, writing the owner's approval
// into a FURY campaign manifest.
// Reminds (PostToolUse): arc42 and ADR triggers, M2 and M3 markers before the gates open, non-loopback hosts in
// configuration, secret-looking assignments, hook tests.
import fs from 'node:fs';
import path from 'node:path';
import { ADR_DIRECTORY, FROZEN_STATUSES, adrStatus, approvedPlan, authorizedAdrs, authorizedFiles, grantsApproval, h10State, isAssistantConfiguration, isCampaignPath, isSecretFile, projectRoot, repoRelative } from './_common.mjs';

const ADR_FILE = new RegExp(`^${ADR_DIRECTORY.replace(/\//g, '\\/')}\\/([A-Z]+-\\d{3})-[^/]+\\.md$`);
const GENERATED = /(^|\/)(target|node_modules)\/|^\.cache\/|^benchmarks\/work\//;
// Same families as the `privacy` control of scripts/foundation/verify.mjs, plus provider token formats.
const WRITTEN_PATTERNS = [
  [/[A-Z]:[\\/]+Users[\\/]+(?!<)[\w.-]+/i, 'chemin personnel (le contrôle `privacy` de verify le refuse)'],
  [/\/home\/(?!runner\b)[a-z][\w-]+\//, 'chemin personnel (le contrôle `privacy` de verify le refuse)'],
  [/-----BEGIN [A-Z ]*PRIVATE KEY-----/, 'clé privée'],
  [/\b(gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,}|sk-[A-Za-z0-9_-]{24,}|AKIA[0-9A-Z]{16}|xox[baprs]-[A-Za-z0-9-]{20,})\b/, 'jeton de fournisseur'],
];
const SECRET_ASSIGNMENT = /\b(?:token|secret|password|passwd|api[_-]?key|authorization)\b["']?\s*[:=]\s*["'][^"'\s]{16,}["']/i;
const STRUCTURAL = [
  [/(^|\/)pom\.xml$/, 'dépendance ou plugin : `04-strategie-solution.md` et un ADR si la dépendance est structurante'],
  [/(^|\/)(Dockerfile|compose[^/]*\.ya?ml)$/, 'conteneur ou déploiement : `05-vue-blocs.md`, `07-vue-deploiement.md`'],
  [/^docs\/api\/heimdall\.yaml$/, 'contrat d\'API : `03`, `06`, `08` et un ADR ; relancer `verify --only=openapi`'],
  [/(^|\/)application[^/]*\.(properties|ya?ml)$/, 'configuration d\'exécution : vérifier l\'adresse par défaut en boucle locale (SEC-001) et le dossier arc42 `08`'],
];
const MARKERS_M2 = /\b(embeddings?|pgvector|qdrant|vectoriel|vector[-_ ]?(store|index|signature)|quota|ordonnancement|fair[-_ ]?share)\b/i;
const MARKERS_M3 = /\b(budget|tarif|facturation|billing|reservation transactionnelle|remote[-_ ]?provider|fournisseur distant)\b/i;
const CONFIG_LIKE = /(^prototypes\/|^benchmarks\/(src|prompts)\/|(^|\/)compose[^/]*\.ya?ml$|\.properties$|\.env\.example$|(^|\/)Dockerfile$)/;
const LOCAL_HOSTS = /^(localhost|127(\.\d+){3}|\[::1\]|::1|host\.docker\.internal|ollama|gateway|heimdall|[a-z0-9-]+\.localhost|example\.(com|org)|www\.w3\.org|json-schema\.org|maven\.apache\.org|www\.apache\.org|schemas\.xmlsoap\.org|github\.com|raw\.githubusercontent\.com|repo\.maven\.apache\.org|spotbugs\.github\.io|quarkus\.io|openapis\.org|spec\.openapis\.org)$/i;

/** Text that the tool call adds to the file: the new strings of an edit, or the whole content of a write. */
export function addedText(input) {
  if (typeof input.content === 'string') return input.content;
  if (Array.isArray(input.edits)) return input.edits.map((edit) => edit.new_string ?? '').join('\n');
  return input.new_string ?? '';
}

/** Content of the file after the tool call, or null when it cannot be computed. */
export function contentAfter(input, before) {
  if (typeof input.content === 'string') return input.content;
  const edits = Array.isArray(input.edits) ? input.edits : [input];
  let text = before ?? '';
  for (const edit of edits) {
    if (typeof edit.old_string !== 'string' || typeof edit.new_string !== 'string') return null;
    if (!text.includes(edit.old_string)) return null;
    text = edit.replace_all ? text.split(edit.old_string).join(edit.new_string) : text.replace(edit.old_string, () => edit.new_string);
  }
  return text;
}

function readIfExists(file) {
  try { return fs.readFileSync(file, 'utf8'); } catch { return null; /* absent or unreadable: nothing to compare with */ }
}

/** `before` is the content of the edited file itself, which differs from the main checkout in a linked worktree. */
function judgeAdr(relative, input, before, environment) {
  const id = ADR_FILE.exec(relative)?.[1];
  if (!id) return null;
  if (authorizedAdrs(environment).includes(id)) return null;
  const statusBefore = adrStatus(before);
  if (statusBefore && FROZEN_STATUSES.includes(statusBefore)) {
    return { decision: 'ask', reason: `${id} est ${statusBefore} : un ADR figé ne se réécrit pas. Écrire un nouvel ADR (le précédent passe à « Remplacé par ») sur décision écrite du propriétaire, qui l'autorise en listant ${id} dans HEIMDALL_ADR_DECISION de .claude/settings.local.json.` };
  }
  const after = contentAfter(input, before);
  if (after !== null && adrStatus(after) === 'Accepté') {
    return { decision: 'ask', reason: `Accepter ${id} est la décision du propriétaire, pas celle d'un assistant. Garder le statut « Proposé » ; le propriétaire autorise l'acceptation en listant ${id} dans HEIMDALL_ADR_DECISION de .claude/settings.local.json.` };
  }
  return null;
}

/** Protected files that the approval opens, for the owner to read before confirming. */
function listAuthorizedFiles(text) {
  let files = [];
  try { files = authorizedFiles(JSON.parse(text)); } catch { return ''; /* the text is not JSON: nothing to list */ }
  return files.length ? ` Il autorise aussi, sans autre demande, la modification de : ${files.join(', ')}.` : '';
}

/**
 * Judges a Edit, Write, MultiEdit or NotebookEdit PreToolUse event.
 * @returns {{decision: 'deny'|'ask', reason: string}|null}
 */
export function evaluateEdit(event, { environment = process.env, root = projectRoot() } = {}) {
  const input = event?.tool_input ?? {};
  const relative = repoRelative(input.file_path ?? input.notebook_path, event?.cwd, root);
  if (!relative) return null;
  if (isSecretFile(relative)) {
    return { decision: 'deny', reason: `Écriture refusée : ${relative} est un fichier de secret ou de configuration locale ; aucun secret ne s'écrit par un assistant.` };
  }
  if (GENERATED.test(relative)) {
    return { decision: 'deny', reason: `Écriture refusée : ${relative} est une sortie générée (ignorée par Git). Modifier la source ou relancer l'outil qui la produit.` };
  }
  const before = readIfExists(path.resolve(event?.cwd || root, input.file_path ?? input.notebook_path));
  const plan = approvedPlan(path.resolve(event?.cwd || root, input.file_path ?? input.notebook_path), root);
  const adr = authorizedFiles(plan).includes(relative) ? null : judgeAdr(relative, input, before, environment);
  if (adr) return adr;
  const text = addedText(input);
  for (const [pattern, label] of WRITTEN_PATTERNS) {
    if (pattern.test(text)) return { decision: 'deny', reason: `Écriture refusée dans ${relative} : ${label}. Utiliser un chemin relatif ou une valeur fictive évidente (ex. <jeton>).` };
  }
  if (/^openspec\/changes\/archive\//.test(relative)) {
    return { decision: 'ask', reason: `${relative} appartient à un changement archivé : l'historique est figé. Confirmer la modification.` };
  }
  if (isAssistantConfiguration(relative)) {
    return { decision: 'ask', reason: `${relative} porte les garde-fous des assistants : confirmer la modification, puis relancer \`node --test ".claude/hooks/tests/*.test.mjs"\`.` };
  }
  // A final content that cannot be computed may carry the approval.
  const after = isCampaignPath(relative) ? contentAfter(input, before) : '';
  if (after === null || (after && grantsApproval(after))) {
    return { decision: 'ask', reason: `${relative} porte l'accord du propriétaire sur une campagne FURY (« approved » à true), qui vaut validation du push et de la fusion. Confirmer que cet accord a été donné.${listAuthorizedFiles(after)}` };
  }
  return null;
}

/** Reminders after an edit: lines of context for the model, never a refusal. */
export function evaluatePostEdit(event, { root = projectRoot() } = {}) {
  const input = event?.tool_input ?? {};
  const relative = repoRelative(input.file_path ?? input.notebook_path, event?.cwd, root);
  if (!relative) return [];
  const text = addedText(input);
  const lines = [];
  if (ADR_FILE.test(relative)) {
    lines.push(`ADR touché (${relative}) : garder son statut « Proposé » sauf décision écrite du propriétaire, mettre à jour la ligne de \`docs/architecture/arc42/09-decisions.md\` (même statut, même date) et relancer \`verify --only=registry,rules,links\`.`);
  }
  for (const [pattern, advice] of STRUCTURAL) {
    if (pattern.test(relative)) lines.push(`Changement d'architecture possible dans ${relative} — ${advice}. Même changement que la documentation (règle arc42).`);
  }
  if (/^prototypes\/[^/]+\/src\/main\//.test(relative)) {
    const gate = h10State(root);
    if (MARKERS_M2.test(text) && gate.state !== 'closed') {
      lines.push(`Marqueur M2 dans ${relative} alors que H-10 n'est pas clos (${gate.text}) : aucun code de passerelle M2 avant la fin de H-10 (ARCH-003). Seul le cadrage H-12 avance.`);
    }
    if (MARKERS_M3.test(text)) {
      lines.push(`Marqueur M3 dans ${relative} : rien de M3 sans un nouvel ADR accepté par le propriétaire (ARCH-003).`);
    }
  }
  if (CONFIG_LIKE.test(relative)) {
    for (const [url] of text.matchAll(/https?:\/\/[^\s"'<>)]+/gi)) {
      let host;
      try { host = new URL(url).hostname; } catch { continue; /* not an address: no host to judge */ }
      if (!LOCAL_HOSTS.test(host)) {
        lines.push(`Hôte non local (${host}) écrit dans ${relative} : aucune destination hors boucle locale ni bascule distante implicite (SEC-001). Retirer ou justifier par un ADR.`);
        break;
      }
    }
  }
  if (SECRET_ASSIGNMENT.test(text)) {
    lines.push(`Affectation qui ressemble à un secret dans ${relative} : le dépôt ne contient aucun jeton ; utiliser une valeur fictive évidente.`);
  }
  if (/^\.claude\/hooks\//.test(relative)) {
    lines.push('Hooks modifiés : rejouer `node --test ".claude/hooks/tests/*.test.mjs"` (au moins un cas bloquant et un cas passant par règle).');
  }
  return lines;
}
