import { vitePlugin as remix } from "@remix-run/dev";
import { installGlobals } from "@remix-run/node";
import { execSync } from "node:child_process";
import { builtinModules } from "node:module";
import { defineConfig, type Plugin } from "vite";
import { vercelPreset } from "@vercel/remix/vite";
import path from "path";

installGlobals();

const isCloudflareBuild = process.env.CLOUDFLARE_BUILD === "1";

function readGit(cmd: string): string {
  try {
    return execSync(cmd, { cwd: __dirname, stdio: ["ignore", "pipe", "ignore"] }).toString().trim();
  } catch {
    return "";
  }
}

const buildCommit = isCloudflareBuild ? readGit("git rev-parse --short HEAD") : "";
const buildSubject = isCloudflareBuild ? readGit("git log -1 --pretty=%s") : "";

function cloudflareEntrySwap(): Plugin {
  const nodeEntry = path.resolve(__dirname, "app/entry.server.tsx");
  const cfEntry = path.resolve(__dirname, "app/entry.server.cloudflare.tsx");
  return {
    name: "cloudflare-entry-swap",
    enforce: "pre",
    resolveId(source, importer) {
      if (!isCloudflareBuild) return null;
      if (source === nodeEntry || (importer && path.resolve(path.dirname(importer), source) === nodeEntry)) {
        return cfEntry;
      }
      if (source.endsWith("/entry.server.tsx") || source.endsWith("/entry.server")) {
        return cfEntry;
      }
      return null;
    },
  };
}

/** hls.js only runs behind browser effects, including in the embedded player. */
function cloudflareHlsShim(): Plugin {
  const shim = "\0cloudflare-hls-shim";
  return {
    name: "cloudflare-hls-shim",
    enforce: "pre",
    resolveId(source, _importer, options) {
      if (source === "hls.js" && options?.ssr) return shim;
    },
    load(id) {
      if (id === shim) return "export default { isSupported: () => false };";
    },
  };
}

export default defineConfig({
  plugins: [
    ...(isCloudflareBuild ? [cloudflareEntrySwap(), cloudflareHlsShim()] : []),
    remix({
      presets: isCloudflareBuild ? [] : [vercelPreset()],
      // Future flags for React Router v7 compatibility
      future: {
        v3_fetcherPersist: true,
        v3_lazyRouteDiscovery: true,
        v3_relativeSplatPath: true,
        v3_singleFetch: true,
        v3_throwAbortReason: true,
      },
    }),
  ],
  resolve: {
    alias: [
      { find: "~/server", replacement: path.resolve(__dirname, "server") },
      { find: "~", replacement: path.resolve(__dirname, "app") },
      ...(isCloudflareBuild
        ? [
            { find: "@remix-run/node", replacement: "@remix-run/cloudflare" },
            { find: "@resvg/resvg-js", replacement: path.resolve(__dirname, "server/cloudflare/resvg-shim.ts") },
            { find: /^harfbuzzjs(\/.*)?$/, replacement: path.resolve(__dirname, "server/cloudflare/harfbuzz-shim.ts") },
          ]
        : []),
    ],
    dedupe: ["react", "react-dom"],
  },
  ...(isCloudflareBuild
    ? {
        define: {
          "process.env.NODE_ENV": JSON.stringify("production"),
          "process.env.BUILD_COMMIT": JSON.stringify(buildCommit),
          "process.env.BUILD_SUBJECT": JSON.stringify(buildSubject),
          "process.env": "globalThis.__CF_ENV__",
        },
        ssr: {
          target: "webworker",
          resolve: {
            conditions: ["workerd", "worker", "browser", "import", "module", "default"],
          },
          noExternal: true,
        },
      }
    : {}),
  build: {
    target: "esnext",
    ...(isCloudflareBuild
      ? {
          rollupOptions: {
            external: [...builtinModules, ...builtinModules.map((m) => `node:${m}`)],
          },
        }
      : {}),
  },
});
