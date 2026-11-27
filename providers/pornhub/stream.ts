import { Stream, ProviderContext } from "../types";
import { extractFlashvars } from "./meta";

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
  const headers = { ...(commonHeaders || {}), Referer: "https://www.pornhub.com/" };
  const res = await axios.get(link, { signal, headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const flashvars = extractFlashvars(html);
  const defs = flashvars?.mediaDefinitions;
  if (!Array.isArray(defs)) throw new Error("PornHub: mediaDefinitions not found");
  const streams: Stream[] = [];
  for (const def of defs) {
    // The mp4/get_media entry returns an empty list live — HLS only.
    if (def?.format !== "hls" || !def?.videoUrl) continue;
    const quality = def.quality ? `${def.quality}p` : undefined;
    streams.push({
      server: "PornHub HLS",
      link: def.videoUrl,
      type: "m3u8",
      quality,
      headers,
    });
  }
  streams.sort(
    (a, b) => (parseInt(b.quality || "0") || 0) - (parseInt(a.quality || "0") || 0)
  );
  return streams;
};
