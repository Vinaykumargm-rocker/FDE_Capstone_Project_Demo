// PreToolUse guard for Book Worm. Bob passes the tool call as JSON on stdin; exit code 2 blocks the call.
// Blocks: reading/writing secret files, editing an applied Flyway migration, force pushes, credentials in a git remote,
// and printing .env from the shell. Everything else is allowed.
import fs from 'node:fs';
import path from 'node:path';

let raw = '';
process.stdin.setEncoding('utf8');
process.stdin.on('data', (chunk) => (raw += chunk));
process.stdin.on('end', () => {
  let event;
  try {
    event = JSON.parse(raw);
  } catch {
    process.exit(0); // not our payload: never block on a parse problem
  }
  const tool = event.tool_name || '';
  const input = event.tool_input || {};
  const reason = check(tool, input, event.cwd || process.cwd());
  if (reason) {
    process.stderr.write(`Blocked by .bob/hooks/guard.mjs: ${reason}\n`);
    process.exit(2);
  }
  process.exit(0);
});

function check(tool, input, cwd) {
  const file = String(input.path || '').replace(/\\/g, '/');

  if (file && /(^|\/)(\.env(\..*)?|local\.properties)$/.test(file)) {
    return `${file} holds secrets; Bob must not read or change it. Use the scripts in scripts/ instead.`;
  }

  const writing = ['write_file', 'apply_diff', 'insert_content', 'search_and_replace'].includes(tool);
  if (writing && /(^|\/)src\/main\/resources\/db\/migration\/V\d+__[^/]*\.sql$/.test(file)) {
    const abs = path.resolve(cwd, file);
    if (fs.existsSync(abs)) {
      return `${file} is an applied Flyway migration and must not be edited. Add a new V<n> file instead.`;
    }
  }

  if (tool === 'execute_command') {
    const cmd = String(input.command || '');
    if (/git\s+push\b[^\n|;&]*(--force\b|--force-with-lease|\s-f\b|\s\+\S)/.test(cmd)) {
      return 'force-pushing is not allowed in this project.';
    }
    if (/git\s+remote\s+(add|set-url)\b[^\n]*:\/\/[^/\s]*@/.test(cmd)) {
      return 'a git remote URL must not contain credentials; use a credential helper or the git-ignored .env.';
    }
    if (/\b(cat|type|more|less|head|tail|gc|Get-Content|Select-String|sls|findstr|grep|rg)\b[^\n|;&]*\.env\b/.test(cmd)) {
      return '.env contains secrets and must not be printed.';
    }
  }
  return null;
}
