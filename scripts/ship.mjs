#!/usr/bin/env node
// ship.mjs — push main as umshere, then build and deploy Elsewhere to Cloudflare Workers.
//
// Usage: npm run ship
//        node scripts/ship.mjs --skip-push     (build & deploy Cloudflare Worker without pushing)
//        node scripts/ship.mjs --skip-deploy   (push main only, do not deploy)
//
// This machine has more than one `gh` login. The active account is often
// heuristicsai, which 403s on umshere/RadioPassport. `gh auth switch` can
// fail on the macOS keyring. SSH is not a fallback (no key).
// ~/.npm is also often root-owned here; npx/npm must use a writable cache.

import { spawnSync } from "node:child_process";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const repoRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const args = new Set(process.argv.slice(2));
const skipPush = args.has("--skip-push");
const skipDeploy = args.has("--skip-deploy") || args.has("--skip-cf") || args.has("--skip-vercel");
const cloudflareAccountId =
  process.env.CLOUDFLARE_ACCOUNT_ID || "85a769bf4c63f8b044252ba1c4278682";
const npmCache =
  process.env.NPM_CACHE || path.join(os.tmpdir(), "elsewhere-npm-cache");

function fail(message) {
  console.error(message);
  process.exit(1);
}

function run(command, commandArgs, options = {}) {
  const result = spawnSync(command, commandArgs, {
    cwd: repoRoot,
    encoding: "utf8",
    stdio: options.stdio ?? "pipe",
    env: options.env ?? process.env,
  });
  if (result.error) fail(`${command}: ${result.error.message}`);
  if (result.status !== 0) {
    const detail = (result.stderr || result.stdout || "").trim();
    fail(
      detail
        ? `${command} ${commandArgs.join(" ")} failed:\n${detail}`
        : `${command} ${commandArgs.join(" ")} failed (exit ${result.status}).`,
    );
  }
  return (result.stdout || "").trim();
}

function git(commandArgs) {
  return run("git", commandArgs);
}

const branch = git(["rev-parse", "--abbrev-ref", "HEAD"]);
if (branch !== "main") {
  fail(`Ship only from main (now on ${branch}).`);
}

if (!skipPush) {
  const token = umshereToken();

  const stamp = `${process.pid}-${Date.now()}`;
  const askDir = mkdtempSync(path.join(os.tmpdir(), "elsewhere-ship-"));
  const tokenFile = path.join(askDir, "token");
  const askPass = path.join(askDir, "askpass.sh");
  writeFileSync(tokenFile, `${token}\n`, { mode: 0o600 });
  writeFileSync(
    askPass,
    `#!/bin/sh\ncase "$1" in\n  *Username*) printf '%s\\n' umshere ;;\n  *) cat ${JSON.stringify(tokenFile)} ;;\nesac\n`,
    { mode: 0o700 },
  );

  console.log("Pushing origin main as umshere…");
  const helper = `!f() { echo username=umshere; echo password=$(cat ${JSON.stringify(tokenFile)}); }; f`;
  try {
    const push = spawnSync("git", ["push", "origin", "HEAD:main"], {
      cwd: repoRoot,
      encoding: "utf8",
      stdio: "inherit",
      env: {
        ...process.env,
        GIT_TERMINAL_PROMPT: "0",
        GIT_ASKPASS: askPass,
        SSH_ASKPASS: askPass,
        // Reset machine gh helpers (heuristicsai), then use umshere once.
        GIT_CONFIG_COUNT: "4",
        GIT_CONFIG_KEY_0: "credential.helper",
        GIT_CONFIG_VALUE_0: "",
        GIT_CONFIG_KEY_1: "credential.https://github.com.helper",
        GIT_CONFIG_VALUE_1: "",
        GIT_CONFIG_KEY_2: "credential.helper",
        GIT_CONFIG_VALUE_2: helper,
        GIT_CONFIG_KEY_3: "credential.https://github.com.helper",
        GIT_CONFIG_VALUE_3: helper,
        ELSEWHERE_SHIP_STAMP: stamp,
      },
    });
    if (push.status !== 0) {
      fail("git push origin main failed. Check umshere auth; do not switch gh accounts.");
    }
  } finally {
    rmSync(askDir, { recursive: true, force: true });
  }
}

if (!skipDeploy) {
  const cfEnv = {
    ...process.env,
    CLOUDFLARE_ACCOUNT_ID: cloudflareAccountId,
    npm_config_cache: npmCache,
  };
  console.log("Building Cloudflare Workers bundle (npm run build:cf)…");
  run("npm", ["run", "build:cf"], { stdio: "inherit", env: cfEnv });
  console.log(`Deploying to Cloudflare Workers (account ${cloudflareAccountId})…`);
  run("npx", ["--cache", npmCache, "wrangler", "deploy"], {
    stdio: "inherit",
    env: cfEnv,
  });
}

function umshereToken() {
  const result = spawnSync("gh", ["auth", "token", "-u", "umshere"], {
    cwd: repoRoot,
    encoding: "utf8",
  });
  const token = (result.stdout || "").trim();
  if (result.status !== 0 || !token) {
    fail(
      "Need a GitHub token for umshere (`gh auth token -u umshere`). Do not push as heuristicsai.",
    );
  }
  return token;
}

console.log("Ship commands finished. Verify elsewheremusic.com before calling it live.");
