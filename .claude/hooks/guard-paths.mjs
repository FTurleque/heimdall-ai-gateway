// PreToolUse (Edit, Write, MultiEdit, NotebookEdit): ADR, secrets, generated output. Rules: rules-paths.mjs.
import { emit, preToolOutput, readEvent, run } from './_common.mjs';
import { evaluateEdit } from './rules-paths.mjs';

run(() => emit(preToolOutput(evaluateEdit(readEvent()))));
