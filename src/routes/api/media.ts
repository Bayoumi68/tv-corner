import { createFileRoute } from "@tanstack/react-router";
import { rewriteM3u8 } from "@/lib/iptv/rewrite-m3u8";
import { assertPublicUrl } from "@/lib/iptv/safe-url";
import { IPTV_AGENTS } from "@/lib/iptv/ua";

export const Route = createFileRoute("/api/media")({
  server: {
    handlers: {
      GET: async ({ request }) => {
        try {
          return await proxyMedia(request);
        } catch (error) {
          const message = error instanceof Error ? error.message : "Could not open the stream";
          return new Response(message, { status: 400 });
        }
      },
    },
  },
});

async function proxyMedia(request: Request): Promise<Response> {
  const target = new URL(request.url).searchParams.get("u")?.trim() ?? "";
  if (!target || target.length > 4000) return new Response("Missing link", { status: 400 });
  let current = assertPublicUrl(target).toString();
  if (new URL(current).pathname.includes("/api/media")) {
    return new Response("Internal link", { status: 400 });
  }

  const range = request.headers.get("range");
  const { upstream, url } = await fetchStream(current, range);
  if (!upstream.ok && upstream.status !== 206) {
    return new Response(null, { status: upstream.status });
  }

  const contentType = upstream.headers.get("content-type") ?? "";
  if (/text\/html|application\/xhtml/i.test(contentType)) {
    return new Response("That is not a stream", { status: 415 });
  }

  if (isPlaylist(url, contentType)) {
    const text = await upstream.text();
    if (text.length > 5_000_000) return new Response("The playlist is too large", { status: 413 });
    const body = text.trimStart().startsWith("#EXT") ? rewriteM3u8(text, url) : text;
    return new Response(body, {
      status: 200,
      headers: {
        "content-type": "application/vnd.apple.mpegurl",
        "cache-control": "no-store",
      },
    });
  }

  const out = new Headers();
  if (contentType) out.set("content-type", contentType);
  const length = upstream.headers.get("content-length");
  if (length) out.set("content-length", length);
  const contentRange = upstream.headers.get("content-range");
  if (contentRange) out.set("content-range", contentRange);
  const acceptRanges = upstream.headers.get("accept-ranges");
  if (acceptRanges) out.set("accept-ranges", acceptRanges);
  out.set("cache-control", "no-store");
  return new Response(upstream.body, { status: upstream.status, headers: out });
}

async function fetchStream(start: string, range: string | null): Promise<{ upstream: Response; url: string }> {
  let last: Response | null = null;
  let lastUrl = start;
  for (const agent of IPTV_AGENTS) {
    const headers = new Headers();
    headers.set("user-agent", agent);
    headers.set("accept", "*/*");
    if (range) headers.set("range", range);
    let current = start;
    let upstream: Response | null = null;
    for (let hop = 0; hop < 4; hop++) {
      assertPublicUrl(current);
      if (new URL(current).pathname.includes("/api/media")) {
        return { upstream: new Response("Internal link", { status: 400 }), url: current };
      }
      upstream = await fetch(current, { headers, redirect: "manual" });
      if (upstream.status >= 300 && upstream.status < 400) {
        const location = upstream.headers.get("location");
        if (!location) break;
        current = new URL(location, current).toString();
        continue;
      }
      break;
    }
    if (!upstream) continue;
    if (upstream.status !== 403 && upstream.status !== 401) return { upstream, url: current };
    last = upstream;
    lastUrl = current;
  }
  return { upstream: last ?? new Response("No response", { status: 502 }), url: lastUrl };
}

function isPlaylist(target: string, contentType: string): boolean {
  if (/mpegurl|m3u8/i.test(contentType)) return true;
  const path = target.split("?")[0]?.toLowerCase() ?? "";
  return path.endsWith(".m3u8") || path.endsWith(".m3u") || /output=m3u8/i.test(target);
}
