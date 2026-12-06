import { createFileRoute } from "@tanstack/react-router";
import { AuthError, pullConnection } from "@/lib/iptv/pull";
import { assertPublicUrl, serverBase } from "@/lib/iptv/safe-url";
import type { Connection } from "@/lib/iptv/types";
import { safeFetch } from "@/server/safe-fetch.server";

export const Route = createFileRoute("/api/iptv/catalog")({
  server: {
    handlers: {
      POST: async ({ request }) => {
        try {
          const connection = parseConnection(await request.json());
          assertConnection(connection);
          const result = await pullConnection(connection, safeFetch);
          return Response.json(result);
        } catch (error) {
          const message = friendlyError(error);
          const status = error instanceof AuthError ? 401 : 400;
          return Response.json({ error: message }, { status });
        }
      },
    },
  },
});

function friendlyError(error: unknown): string {
  const message = error instanceof Error ? error.message : "Something went wrong";
  if (/fetch failed|ENOTFOUND|EAI_AGAIN|ECONNREFUSED|ETIMEDOUT|getaddrinfo|network/i.test(message)) {
    return "Could not reach the server. Check the address and the connection.";
  }
  return message;
}

function parseConnection(body: unknown): Connection {
  if (!body || typeof body !== "object") throw new Error("Incomplete request");
  const record = body as Record<string, unknown>;
  if (record.kind === "m3u") {
    if (typeof record.url !== "string" || record.url.trim().length === 0 || record.url.length > 2000) {
      throw new Error("The playlist link is not valid");
    }
    return { kind: "m3u", url: record.url.trim() };
  }
  if (record.kind === "xtream") {
    if (
      typeof record.server !== "string" ||
      typeof record.username !== "string" ||
      typeof record.password !== "string"
    ) {
      throw new Error("The server details are incomplete");
    }
    if (record.server.length > 500 || record.username.length > 200 || record.password.length > 200) {
      throw new Error("Those details are too long");
    }
    return {
      kind: "xtream",
      server: record.server.trim(),
      username: record.username.trim(),
      password: record.password,
    };
  }
  throw new Error("Unknown server type");
}

function assertConnection(connection: Connection) {
  if (connection.kind === "m3u") {
    const raw = /^https?:\/\//i.test(connection.url) ? connection.url : `http://${connection.url}`;
    assertPublicUrl(raw);
    return;
  }
  assertPublicUrl(serverBase(connection.server));
}
