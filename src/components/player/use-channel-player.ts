import { useEffect, useState, type RefObject } from "react";
import { mediaProxyUrl } from "@/lib/iptv/paths";

type Status = "idle" | "loading" | "playing" | "error";

export function useChannelPlayer(videoRef: RefObject<HTMLVideoElement | null>, source: string | null) {
  const [status, setStatus] = useState<Status>(source ? "loading" : "idle");
  const [message, setMessage] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);
  const [seen, setSeen] = useState(source);

  if (source !== seen) {
    setSeen(source);
    setAttempt(0);
    setStatus(source ? "loading" : "idle");
    setMessage(null);
  }

  useEffect(() => {
    const video = videoRef.current;
    if (!video || !source) return;
    let dead = false;
    let hls: { destroy: () => void } | null = null;
    let ts: { destroy: () => void } | null = null;
    const cleanups: (() => void)[] = [];

    const pageIsHttps = window.location.protocol === "https:";
    const useProxy = attempt > 0 || (pageIsHttps && source.startsWith("http:"));
    const playUrl = useProxy ? mediaProxyUrl(source) : source;
    const kind = streamKind(source);

    const fail = (text: string) => {
      if (dead) return;
      if (!useProxy) {
        setAttempt((value) => value + 1);
        return;
      }
      setStatus("error");
      setMessage(text);
    };

    const markPlaying = () => {
      if (!dead) setStatus("playing");
    };

    setStatus("loading");
    setMessage(null);

    const start = async () => {
      try {
        if (kind === "hls") {
          const mod = await import("hls.js");
          if (dead) return;
          const Hls = mod.default;
          if (Hls.isSupported()) {
            const player = new Hls({
              enableWorker: false,
              lowLatencyMode: false,
              capLevelToPlayerSize: true,
              manifestLoadingTimeOut: 20000,
              fragLoadingTimeOut: 30000,
            });
            hls = player;
            player.attachMedia(video);
            player.loadSource(playUrl);
            player.on(Hls.Events.MANIFEST_PARSED, () => {
              markPlaying();
              void video.play().catch(() => undefined);
            });
            player.on(Hls.Events.ERROR, (_event, data) => {
              if (!data.fatal) return;
              fail("This channel is not responding. Try another one.");
            });
            return;
          }
        }

        if (kind === "ts") {
          const mod = await import("mpegts.js");
          if (dead) return;
          const mpegts = mod.default;
          if (mpegts.isSupported()) {
            const player = mpegts.createPlayer(
              { type: "mse", isLive: true, url: playUrl },
              { enableWorker: false, enableStashBuffer: false, liveBufferLatencyChasing: true },
            );
            ts = player;
            player.attachMediaElement(video);
            player.on(mpegts.Events.ERROR, () => fail("The stream dropped, or this TV cannot play that format."));
            player.on(mpegts.Events.MEDIA_INFO, () => {
              markPlaying();
              void video.play().catch(() => undefined);
            });
            player.load();
            try {
              player.play();
            } catch {
              fail("Could not start the stream.");
            }
            return;
          }
        }

        const onData = () => markPlaying();
        const onError = () => fail("Could not open this video on the TV.");
        video.addEventListener("loadeddata", onData);
        video.addEventListener("error", onError);
        cleanups.push(() => {
          video.removeEventListener("loadeddata", onData);
          video.removeEventListener("error", onError);
        });
        video.src = playUrl;
        void video.play().catch(() => undefined);
      } catch {
        fail("Something went wrong while opening the channel.");
      }
    };

    void start();

    return () => {
      dead = true;
      for (const cleanup of cleanups) cleanup();
      hls?.destroy();
      try {
        ts?.destroy();
      } catch {
        /* player already gone */
      }
      video.removeAttribute("src");
      video.load();
    };
  }, [attempt, source, videoRef]);

  return {
    status,
    message,
    retry: () => setAttempt((value) => value + 1),
  };
}

function streamKind(url: string): "hls" | "ts" | "file" {
  const value = url.toLowerCase();
  if (value.includes(".m3u8") || value.includes("output=m3u8")) return "hls";
  if (value.includes(".ts") || value.includes("output=ts") || value.includes(".m2ts")) return "ts";
  return "file";
}
