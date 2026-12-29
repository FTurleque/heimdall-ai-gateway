import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { benchDir, sha256 } from './corpus.mjs';
import { serverTimings } from './timing.mjs';

export const repoDir = join(benchDir, '..');
export const workDir = join(benchDir, 'work');
export const windows = process.platform === 'win32';

/** Frozen parameters: every change alters the campaign digest. */
export const parameters = {
  modele: 'granite4:7b-a1b-h',
  modele_simule: 'simulateur',
  temperature: 0,
  graine: 42,
  contexte_jetons: 8192,
  sortie_jetons: 400,
  gabarit_passerelle: '<article>{text}</article>',
  delai_simule_ms: 200,
  delai_client_ms: 120_000,
  series: [1, 2, 3],
  concurrences: [1, 2, 6],
  passages: 3,
  prechauffages: 3,
  demarrages_froids: 5,
};

export const ports = { simulateur: 11600, moteur: 11500, litellm: 4100, portkey: 8787, quarkus: 8085 };
export const WITNESS = 'ollama-direct';

const bearer = (token) => (token ? { authorization: `Bearer ${token}` } : {});
const openAiBody = (context, text, model) => ({
  model, stream: false, temperature: parameters.temperature, seed: parameters.graine, max_tokens: parameters.sortie_jetons,
  messages: [{ role: 'system', content: context.prompt }, { role: 'user', content: text }],
});
const readOpenAi = (body) => ({
  texte: body.choices?.[0]?.finish_reason === 'stop' ? body.choices[0].message?.content : undefined,
  jetons_sortie: body.usage?.completion_tokens ?? null,
});

/** Jar of the gateway, relative to the repository. */
export const quarkusJar = 'prototypes/quarkus-gateway/target/quarkus-app/quarkus-run.jar';

/** Version of the gateway: the one of its contract. */
export const gatewayVersion = /^ {2}version: ['"]?([^\s'"]+)['"]?$/m.exec(readFileSync(join(repoDir, 'docs/api/heimdall.yaml'), 'utf8'))[1];

function quarkus(id, { env, ...definition } = {}) {
  return {
    id, version: gatewayVersion, port: ports.quarkus, ready: '/health/live', files: [quarkusJar],
    command: (context) => ({
      file: context.java, args: ['-jar', join(repoDir, quarkusJar)],
      env: {
        HEIMDALL_PORT: String(ports.quarkus), HEIMDALL_ENGINE_URL: context.engine, HEIMDALL_ENGINE_MODEL: context.model,
        HEIMDALL_ENGINE_INSTRUCTION: context.prompt,
        // The gateway refuses a template without its tags: they are all it adds to the message of the other paths.
        HEIMDALL_ENGINE_MESSAGE_TEMPLATE: parameters.gabarit_passerelle, HEIMDALL_ENGINE_CONTEXT_TOKENS: String(parameters.contexte_jetons),
        HEIMDALL_CLIENTS_ARGOS_TOKEN: context.tokens.argos, HEIMDALL_CLIENTS_ARGOS_OPERATIONS: 'summary',
        HEIMDALL_CLIENTS_MORPHEUS_TOKEN: context.tokens.morpheus,
        ...env,
      },
    }),
    request: (context, text, token = context.tokens.argos) => ({ path: '/v1/summaries', headers: bearer(token), body: { text } }),
    read: (body, headers) => {
      const timing = serverTimings(headers.get('server-timing'));
      return { texte: body.summary, attente_ms: timing.queue ?? null, fournisseur_ms: timing.engine ?? null };
    },
    ...definition,
  };
}

export const tokenizerCache = '.cache/litellm-tokenizers';

/** System tools are started from their fixed location, never looked up through PATH. */
export const nvidiaSmi = windows ? join(process.env.SystemRoot, 'System32', 'nvidia-smi.exe') : '/usr/bin/nvidia-smi';
const litellm = windows ? '.cache/litellm/Scripts/litellm.exe' : '.cache/litellm/bin/litellm';
const portkey = 'benchmarks/candidates/portkey/node_modules/@portkey-ai/gateway/build/start-server.js';

/** Each candidate keeps its own input contract; the bench translates the same logical request. */
export const candidates = [
  {
    id: WITNESS, version: '0.40.22', port: null, ready: null, files: [], command: null,
    request: (context, text) => ({
      path: '/api/chat', headers: {},
      body: {
        model: context.model, stream: false,
        messages: [{ role: 'system', content: context.prompt }, { role: 'user', content: text }],
        options: {
          temperature: parameters.temperature, seed: parameters.graine, num_ctx: parameters.contexte_jetons,
          num_predict: parameters.sortie_jetons,
        },
      },
    }),
    read: (body) => ({
      texte: body.done_reason === 'stop' ? body.message?.content : undefined,
      fournisseur_ms: body.total_duration / 1e6, chargement_ms: body.load_duration / 1e6,
      jetons_sortie: body.eval_count ?? null, debit_jetons_s: body.eval_duration ? body.eval_count / (body.eval_duration / 1e9) : null,
    }),
  },
  {
    id: 'litellm-proxy', version: '1.108.26', port: ports.litellm, ready: '/health/liveliness', files: [litellm],
    command: (context) => ({
      file: join(repoDir, litellm),
      args: ['--config', join(benchDir, 'candidates/litellm/config.yaml'), '--host', '127.0.0.1', '--port', String(ports.litellm)],
      env: {
        BENCH_LITELLM_MODEL: `ollama_chat/${context.model}`, BENCH_ENGINE_URL: context.engine,
        BENCH_TOKEN_ARGOS: context.tokens.argos, BENCH_TOKEN_MORPHEUS: context.tokens.morpheus,
        LITELLM_MASTER_KEY: `sk-${context.tokens.administration}`,
        LITELLM_OFFLINE_MODE: 'true', LITELLM_LOCAL_MODEL_COST_MAP: 'True', LITELLM_TELEMETRY_DISABLED: 'true',
        CUSTOM_TIKTOKEN_CACHE_DIR: join(repoDir, tokenizerCache), PYTHONUTF8: '1',
      },
    }),
    request: (context, text, token = context.tokens.argos) => ({
      path: '/v1/chat/completions', headers: bearer(token), body: openAiBody(context, text, 'resume-local'),
    }),
    read: (body, headers) => {
      const elapsed = Number.parseFloat(headers.get('x-litellm-response-duration-ms'));
      const overhead = Number.parseFloat(headers.get('x-litellm-overhead-duration-ms'));
      return { ...readOpenAi(body), fournisseur_ms: elapsed > overhead ? elapsed - overhead : null };
    },
  },
  {
    id: 'portkey-gateway', version: '1.15.2', port: ports.portkey, ready: '/', files: [portkey],
    command: () => ({
      file: process.execPath, args: [join(repoDir, portkey), '--headless', `--port=${ports.portkey}`],
      env: { NODE_ENV: 'production' },
    }),
    request: (context, text, token = context.tokens.argos) => ({
      path: '/v1/chat/completions',
      headers: {
        ...bearer(token), 'x-portkey-provider': 'ollama', 'x-portkey-custom-host': context.engine,
        'x-portkey-request-timeout': '30000',
      },
      body: openAiBody(context, text, context.model),
    }),
    read: (body) => readOpenAi(body),
  },
  quarkus('prototype-quarkus'),
  quarkus('prototype-quarkus-attente-longue', {
    env: { HEIMDALL_MAX_WAIT: '100S', HEIMDALL_MAX_TOTAL: '110S' },
    variante: 'attente 100 s et total 110 s, pour comparer les latences sans refus',
    concurrences: [2, 6],
    profils: ['reel'],
  }),
];

export const parameterDigest = () => sha256(JSON.stringify(parameters));

/** Refuses every target that is not a loopback address. */
export function assertLoopback(url) {
  const { hostname, protocol } = new URL(url);
  if (protocol !== 'http:' || !/^(127(\.\d{1,3}){3}|localhost|\[::1\])$/.test(hostname)) {
    throw new Error(`Destination refusée, hors boucle locale : ${protocol}//${hostname}`);
  }
  return url;
}
