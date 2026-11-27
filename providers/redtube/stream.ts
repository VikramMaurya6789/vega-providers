import { Stream, ProviderContext } from "../types";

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
  const headers = {
    ...(commonHeaders || {}),
    Referer: "https://www.redtube.com/",
  };
  const res = await axios.get(link, { signal, headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const defsMatch = html.match(/"mediaDefinitions"\s*:\s*(\[[\s\S]*?\])\s*[,}]/);
  if (!defsMatch) throw new Error("RedTube: mediaDefinitions not found");
  const defs = JSON.parse(defsMatch[1].replace(/\\\//g, "/"));
  const streams: Stream[] = [];
  for (const def of defs) {
    if (!def?.videoUrl) continue;
    const resolveUrl = def.videoUrl.startsWith("http")
      ? def.videoUrl
      : `https://www.redtube.com${def.videoUrl}`;
    try {
      const resolved = await axios.get(resolveUrl, { signal, headers });
      const items = Array.isArray(resolved.data) ? resolved.data : [];
      for (const item of items) {
        if (!item?.videoUrl) continue;
        const quality = String(item.quality || "");
        streams.push({
          server: def.format === "hls" ? "RedTube HLS" : "RedTube MP4",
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
  // MP4 first for download-friendliness, then higher quality first
  streams.sort((a, b) => {
    if (a.type !== b.type) return a.type === "mp4" ? -1 : 1;
    return (parseInt(b.quality || "0") || 0) - (parseInt(a.quality || "0") || 0);
  });
  return streams;
};
