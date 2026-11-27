import { Stream, ProviderContext } from "../types";
import { cleanLink } from "./meta";

export const getStream = async function ({
  link,
  signal,
  providerContext,
}: {
  link: string;
  type: string;
  signal: AbortSignal;
  providerContext: ProviderContext;
  isDownload?: boolean;
}): Promise<Stream[]> {
  const { axios, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://www.brazzers.com/" };
  let mbBase = "";
  const frag = String(link).match(/#mb=(.+)$/);
  if (frag) mbBase = frag[1];
  if (!mbBase) {
    // Fallback: scrape the scene page for its preview clip.
    const res = await axios.get(cleanLink(link), { signal, headers, responseType: "text" });
    const html = typeof res.data === "string" ? res.data : String(res.data || "");
    const m = html.match(/https:\/\/prog-public-ht\.project1content\.com\/[^"'\s]*?mediabook\//);
    if (m) mbBase = m[0];
  }
  if (!mbBase) throw new Error("Brazzers: preview clip not found");
  // Full scenes are members-only; the public mediabook preview is what plays.
  return [
    { server: "Brazzers Preview", link: `${mbBase}mediabook_720p.mp4`, type: "mp4", quality: "720p", headers },
    { server: "Brazzers Preview", link: `${mbBase}mediabook_320p.mp4`, type: "mp4", quality: "320p", headers },
  ];
};
