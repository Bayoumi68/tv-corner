import { createFileRoute } from "@tanstack/react-router";
import { Look } from "@/components/player/look";

export const Route = createFileRoute("/")({ component: Home });

function Home() {
  return <Look />;
}
