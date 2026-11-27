import { Stream, ProviderContext } from "../types";
import { extractDefs } from "./meta";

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
  const headers = { ...(commonHeaders || {}), Referer: "https://www.youporn.com/" };
  let defs: any[] | null = null;
  let lastErr: any = null;
  for (let i = 0; i < 3 && !defs; i++) {
    try {
      const res = await axios.get(link, { signal, headers, responseType: "text" });
      const html = typeof res.data === "string" ? res.data : String(res.data || "");
      defs = extractDefs(html);
    } catch (e) {
      lastErr = e;
    }
  }
  if (!defs) throw lastErr || new Error("YouPorn: mediaDefinitions not found");
  const streams: Stream[] = [];
  for (const def of defs) {
    if (!def?.videoUrl) continue;
    try {
      const resolved = await axios.get(def.videoUrl, { signal, headers });
      const items = Array.isArray(resolved.data) ? resolved.data : [];
      for (const item of items) {
        if (!item?.videoUrl) continue;
        const quality = String(item.quality || "");
        streams.push({
          server: def.format === "hls" ? "YouPorn HLS" : "YouPorn MP4",
          link: item.videoUrl,
          type: def.format === "hls" ? "m3u8" : "mp4",
          quality: quality ? `${quality}p` : undefined,
          headers,
        });
      }
    } catch {
      // one format failing should not kill the other
    }
  }
  if (!streams.length) throw new Error("YouPorn: stream resolution failed");
  streams.sort((a, b) => {
    if (a.type !== b.type) return a.type === "mp4" ? -1 : 1;
    return (parseInt(b.quality || "0") || 0) - (parseInt(a.quality || "0") || 0);
  });
  return streams;
};
