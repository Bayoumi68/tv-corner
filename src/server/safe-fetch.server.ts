import { assertPublicUrl } from "@/lib/iptv/safe-url";
import { IPTV_UA } from "@/lib/iptv/ua";

export async function safeFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const raw = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
  let current = assertPublicUrl(raw).toString();
  const headers = new Headers(init?.headers);
  if (!headers.has("user-agent")) headers.set("user-agent", IPTV_UA);
  for (let hop = 0; hop < 4; hop++) {
    assertPublicUrl(current);
    const res = await fetch(current, { ...init, headers, redirect: "manual" });
    if (res.status >= 300 && res.status < 400) {
      const location = res.headers.get("location");
      if (!location) return res;
      current = new URL(location, current).toString();
      continue;
    }
    return res;
  }
  throw new Error("The server redirected too many times");
}
