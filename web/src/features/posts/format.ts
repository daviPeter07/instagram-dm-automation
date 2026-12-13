import type { Post } from "./types";

const day = new Intl.DateTimeFormat("pt-BR", { day: "numeric", month: "short", year: "numeric" });
const moment = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });

export const formatDay = (iso: string) => day.format(new Date(iso));
export const formatMoment = (iso: string) => moment.format(new Date(iso));

/** A legenda pode não vir da Meta; a data serve de nome. */
export function postName(post: Post) {
  const kind = post.mediaType === "VIDEO" ? "Vídeo" : "Post";
  return post.caption?.split("\n")[0]?.trim() || `${kind} de ${formatDay(post.publishedAt)}`;
}
