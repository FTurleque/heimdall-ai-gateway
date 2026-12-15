// PostToolUse (Edit, Write, MultiEdit): reminders for the model, never a refusal. Rules: rules-paths.mjs.
import { additionalContext, emit, readEvent, run } from './_common.mjs';
import { evaluatePostEdit } from './rules-paths.mjs';

run(() => emit(additionalContext('PostToolUse', evaluatePostEdit(readEvent()))));
