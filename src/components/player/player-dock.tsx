import { LoaderCircle, Star, X } from "lucide-react";
import { useRef } from "react";
import type { Channel } from "@/lib/iptv/organize";
import { familyLabel } from "@/lib/iptv/organize";
import { useChannelPlayer } from "@/components/player/use-channel-player";

type PlayerDockProps = {
  channel: Channel;
  favored: boolean;
  onFav: () => void;
  onStop: () => void;
  onPrev: (() => void) | null;
  onNext: (() => void) | null;
};

export function PlayerDock({ channel, favored, onFav, onStop, onPrev, onNext }: PlayerDockProps) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const { status, message, retry } = useChannelPlayer(videoRef, channel.url);

  return (
    <section className="shrink-0 border-b border-border bg-surface px-3 py-3 md:px-4">
      <div className="flex flex-col gap-3 md:flex-row md:items-start">
        <div className="relative aspect-video w-full max-h-56 overflow-hidden rounded-xl bg-bg md:max-h-none md:w-96">
          <video ref={videoRef} className="h-full w-full" controls playsInline autoPlay />
          {status === "loading" ? (
            <p className="pointer-events-none absolute inset-0 flex items-center justify-center gap-2 bg-bg/80 text-base text-fg">
              <LoaderCircle className="size-5 animate-spin" />
              Opening the stream…
            </p>
          ) : null}
          {status === "error" ? (
            <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-bg/90 px-4 text-center">
              <p className="text-sm leading-relaxed text-danger">{message}</p>
              <button
                type="button"
                data-tv
                className="h-11 rounded-xl bg-primary px-4 text-base font-semibold text-primary-fg"
                onClick={retry}
              >
                Try again
              </button>
            </div>
          ) : null}
        </div>
        <div className="min-w-0 flex-1">
          <p className="flex items-center gap-2 text-sm font-medium text-primary">
            <span className="size-2 rounded-full bg-primary" aria-hidden />
            Now playing
          </p>
          <h2 className="channel-name mt-1 text-xl font-semibold leading-snug md:text-2xl">{channel.name}</h2>
          <p className="channel-name mt-1 text-sm text-muted">
            {familyLabel(channel.family)} · {channel.group}
          </p>
          <div className="mt-3 flex flex-wrap gap-2">
            <button
              type="button"
              data-tv
              className="h-12 rounded-xl bg-primary px-4 text-base font-semibold text-primary-fg"
              onClick={onFav}
            >
              <span className="inline-flex items-center gap-2">
                <Star className={`size-4 ${favored ? "fill-primary" : ""}`} />
                {favored ? "In favorites" : "Favorite"}
              </span>
            </button>
            <button
              type="button"
              data-tv
              className="h-12 rounded-xl bg-surface-2 px-4 text-base disabled:opacity-40"
              onClick={onPrev ?? undefined}
              disabled={!onPrev}
            >
              Previous
            </button>
            <button
              type="button"
              data-tv
              className="h-12 rounded-xl bg-surface-2 px-4 text-base disabled:opacity-40"
              onClick={onNext ?? undefined}
              disabled={!onNext}
            >
              Next
            </button>
            <button
              type="button"
              data-tv
              className="inline-flex h-12 items-center gap-2 rounded-xl bg-surface-2 px-4 text-base"
              onClick={onStop}
            >
              <X className="size-4" />
              Close
            </button>
          </div>
        </div>
      </div>
    </section>
  );
}
