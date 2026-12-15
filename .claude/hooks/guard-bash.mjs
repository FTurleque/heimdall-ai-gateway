// PreToolUse (Bash, PowerShell): Git, GitHub, OpenSpec and network guard. Rules: rules-bash.mjs.
import { emit, preToolOutput, readEvent, run } from './_common.mjs';
import { evaluateCommand } from './rules-bash.mjs';

run(() => emit(preToolOutput(evaluateCommand(readEvent()))));
