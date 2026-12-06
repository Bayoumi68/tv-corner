import { apiPath } from "@/lib/iptv/paths";
import { AuthError, pullConnection } from "@/lib/iptv/pull";
import type { Connection, PullResult } from "@/lib/iptv/types";

export async function loadCatalog(connection: Connection): Promise<PullResult> {
  let directError: Error | null = null;
  try {
    return await pullConnection(connection);
  } catch (error) {
    if (error instanceof AuthError) throw error;
    directError = error instanceof Error ? error : new Error("No direct connection");
  }

  let res: Response;
  try {
    res = await fetch(apiPath("/api/iptv/catalog"), {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify(connection),
    });
  } catch {
    throw new Error(directError?.message || "No connection to the server");
  }
  const data = (await res.json().catch(() => null)) as (PullResult & { error?: string }) | null;
  if (!res.ok || !data || !Array.isArray(data.channels)) {
    throw new Error(data?.error || directError?.message || "Could not reach the server");
  }
  return data;
}
