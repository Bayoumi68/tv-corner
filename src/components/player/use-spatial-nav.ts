type Direction = "up" | "down" | "left" | "right";

export function moveTvFocus(dir: Direction) {
  const nodes = [...document.querySelectorAll<HTMLElement>("[data-tv]")].filter((el) => {
    if (el.hasAttribute("disabled") || el.getAttribute("aria-disabled") === "true") return false;
    const rect = el.getBoundingClientRect();
    return rect.width > 0 && rect.height > 0;
  });
  if (nodes.length === 0) return;
  const active = document.activeElement as HTMLElement | null;
  if (!active || !nodes.includes(active)) {
    nodes[0]?.focus();
    return;
  }
  const current = active.getBoundingClientRect();
  const cx = current.left + current.width / 2;
  const cy = current.top + current.height / 2;
  let best: HTMLElement | null = null;
  let bestScore = Number.POSITIVE_INFINITY;
  for (const el of nodes) {
    if (el === active) continue;
    const rect = el.getBoundingClientRect();
    const x = rect.left + rect.width / 2;
    const y = rect.top + rect.height / 2;
    const dx = x - cx;
    const dy = y - cy;
    const primary = dir === "left" ? -dx : dir === "right" ? dx : dir === "up" ? -dy : dy;
    if (primary < 8) continue;
    const secondary = dir === "left" || dir === "right" ? Math.abs(dy) : Math.abs(dx);
    const overlap =
      dir === "left" || dir === "right"
        ? Math.min(current.bottom, rect.bottom) - Math.max(current.top, rect.top)
        : Math.min(current.right, rect.right) - Math.max(current.left, rect.left);
    const score = primary + secondary * (overlap > 0 ? 0.35 : 2.6);
    if (score < bestScore) {
      bestScore = score;
      best = el;
    }
  }
  if (!best) return;
  best.focus();
  best.scrollIntoView({ block: "nearest", inline: "nearest" });
}
