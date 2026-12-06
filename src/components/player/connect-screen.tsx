import { Link2, Server, Trash2 } from "lucide-react";
import { useState } from "react";
import { hostLabel } from "@/lib/iptv/safe-url";
import type { Connection, M3uConn, XtreamConn } from "@/lib/iptv/types";
import type { SavedServer } from "@/lib/iptv/storage";

type ConnectScreenProps = {
  servers: SavedServer[];
  busy: boolean;
  error: string | null;
  onConnect: (connection: Connection, label: string) => void;
  onDemo: () => void;
  onDelete: (id: string) => void;
};

const fieldClass =
  "h-14 w-full rounded-xl border border-border bg-bg px-4 text-lg text-fg outline-none placeholder:text-muted";

export function ConnectScreen({ servers, busy, error, onConnect, onDemo, onDelete }: ConnectScreenProps) {
  const [server, setServer] = useState("");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [showPass, setShowPass] = useState(false);
  const [m3u, setM3u] = useState("");
  const [localError, setLocalError] = useState<string | null>(null);

  const message = localError || error;

  return (
    <div className="min-h-0 flex-1 overflow-y-auto">
      <div className="mx-auto flex w-full max-w-3xl flex-col gap-5 p-4 md:p-8">
        <div>
          <h2 className="text-3xl font-semibold">Connect a channel server</h2>
          <p className="mt-2 max-w-2xl text-base leading-relaxed text-muted">
            Use the same server address, username, and password. Groups land on their own rows, and each channel name is shown in full.
          </p>
        </div>
        {message ? (
          <p role="alert" className="rounded-xl border border-border bg-surface px-4 py-3 text-base text-danger">
            {message}
          </p>
        ) : null}

        <form
          className="flex flex-col gap-3 rounded-2xl border border-border bg-surface p-4 md:p-5"
          onSubmit={(event) => {
            event.preventDefault();
            setLocalError(null);
            try {
              const connection = xtreamFromFields(server, username, password);
              onConnect(connection, hostLabel(connection.server));
            } catch (err) {
              setLocalError(err instanceof Error ? err.message : "Check the details");
            }
          }}
        >
          <div className="flex items-center gap-2">
            <Server className="size-5 text-primary" />
            <h3 className="text-xl font-semibold">Server login</h3>
          </div>
          <label className="flex flex-col gap-2 text-sm text-muted">
            Server address
            <input
              data-tv
              className={fieldClass}
              value={server}
              autoCapitalize="off"
              autoCorrect="off"
              spellCheck={false}
              placeholder="example.com:8080"
              onChange={(event) => setServer(event.target.value)}
            />
          </label>
          <label className="flex flex-col gap-2 text-sm text-muted">
            Username
            <input
              data-tv
              className={fieldClass}
              value={username}
              autoCapitalize="off"
              autoCorrect="off"
              spellCheck={false}
              onChange={(event) => setUsername(event.target.value)}
            />
          </label>
          <label className="flex flex-col gap-2 text-sm text-muted">
            Password
            <span className="flex gap-2">
              <input
                data-tv
                className={fieldClass}
                type={showPass ? "text" : "password"}
                value={password}
                autoCapitalize="off"
                autoCorrect="off"
                spellCheck={false}
                onChange={(event) => setPassword(event.target.value)}
              />
              <button
                type="button"
                data-tv
                className="h-14 shrink-0 rounded-xl bg-surface-2 px-4 text-base"
                onClick={() => setShowPass((value) => !value)}
              >
                {showPass ? "Hide" : "Show"}
              </button>
            </span>
          </label>
          <button
            type="submit"
            data-tv
            disabled={busy}
            className="h-14 rounded-xl bg-primary text-lg font-semibold text-primary-fg disabled:opacity-50"
          >
            {busy ? "Loading channels…" : "Connect"}
          </button>
        </form>

        <form
          className="flex flex-col gap-3 rounded-2xl border border-border bg-surface p-4 md:p-5"
          onSubmit={(event) => {
            event.preventDefault();
            setLocalError(null);
            try {
              const connection = m3uFromField(m3u);
              onConnect(connection, hostLabel(connection.url));
            } catch (err) {
              setLocalError(err instanceof Error ? err.message : "Check the link");
            }
          }}
        >
          <div className="flex items-center gap-2">
            <Link2 className="size-5 text-primary" />
            <h3 className="text-xl font-semibold">Or an M3U playlist link</h3>
          </div>
          <label className="flex flex-col gap-2 text-sm text-muted">
            Playlist URL
            <input
              data-tv
              className={fieldClass}
              value={m3u}
              autoCapitalize="off"
              autoCorrect="off"
              spellCheck={false}
              placeholder="http://server/get.php?username=..."
              onChange={(event) => setM3u(event.target.value)}
            />
          </label>
          <button
            type="submit"
            data-tv
            disabled={busy}
            className="h-14 rounded-xl bg-surface-2 text-lg font-semibold disabled:opacity-50"
          >
            Open playlist
          </button>
        </form>

        {servers.length > 0 ? (
          <section className="flex flex-col gap-2">
            <h3 className="text-lg font-semibold">Saved on this TV</h3>
            {servers.map((item) => (
              <div key={item.id} className="flex items-stretch gap-2">
                <button
                  type="button"
                  data-tv
                  disabled={busy}
                  className="channel-name min-w-0 flex-1 rounded-xl bg-surface px-4 py-3 text-start text-base disabled:opacity-50"
                  onClick={() => onConnect(item.connection, item.label)}
                >
                  <span className="block font-medium">{item.label}</span>
                  <span className="mt-1 block text-sm text-muted">
                    {item.connection.kind === "xtream" ? item.connection.username : "M3U playlist"}
                  </span>
                </button>
                <button
                  type="button"
                  data-tv
                  className="flex w-14 items-center justify-center rounded-xl bg-surface text-muted"
                  aria-label={`Delete ${item.label}`}
                  onClick={() => onDelete(item.id)}
                >
                  <Trash2 className="size-5" />
                </button>
              </div>
            ))}
          </section>
        ) : null}

        <button
          type="button"
          data-tv
          className="h-14 rounded-xl border border-border text-base"
          onClick={onDemo}
        >
          Preview the launcher without a server
        </button>
        <p className="text-sm leading-relaxed text-muted">
          Internet servers play on the TV. A server inside the house works when the TV is on the same Wi-Fi.
        </p>
      </div>
    </div>
  );
}

function xtreamFromFields(server: string, username: string, password: string): XtreamConn {
  let host = server.trim();
  let user = username.trim();
  let pass = password;
  if (!host) throw new Error("Enter the server address");
  const proto = /^https?:\/\//i.test(host) ? host : `http://${host}`;
  try {
    const url = new URL(proto);
    user = user || url.searchParams.get("username") || "";
    pass = pass || url.searchParams.get("password") || "";
    if (/\/(get|player_api|xmltv)\.php$/i.test(url.pathname) || url.search) {
      url.pathname = url.pathname.replace(/\/(get|player_api|xmltv)\.php$/i, "/");
      url.search = "";
      url.hash = "";
      url.username = "";
      url.password = "";
      host = url.toString();
    }
  } catch {
    throw new Error("That server address is not valid");
  }
  if (!user || !pass) throw new Error("Enter the username and password");
  return { kind: "xtream", server: host, username: user, password: pass };
}

function m3uFromField(url: string): M3uConn {
  const trimmed = url.trim();
  if (!trimmed) throw new Error("Paste the playlist link");
  return { kind: "m3u", url: trimmed };
}
