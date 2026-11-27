import { Stream, ProviderContext } from "../types";
import { extractEpornerId } from "./meta";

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
  const headers = { ...(commonHeaders || {}), Referer: "https://www.eporner.com/" };
  const id = extractEpornerId(link);
  const pageUrl = link.startsWith("http") ? link : `https://www.eporner.com/video-${id}/`;
  const res = await axios.get(pageUrl, { signal, headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const regex = /\/dload\/[A-Za-z0-9]+\/(\d+)\/([A-Za-z0-9._-]+\.mp4)/g;
  const seen = new Set<string>();
  const streams: Stream[] = [];
  let m: RegExpExecArray | null;
  while ((m = regex.exec(html)) !== null) {
    const resLabel = m[1];
    const file = m[2];
    const isAv1 = /-av1\.mp4$/i.test(file);
    const key = `${resLabel}-${isAv1 ? "av1" : "h264"}`;
    if (seen.has(key)) continue;
    seen.add(key);
    const fullPath = m[0];
    streams.push({
      server: isAv1 ? "Eporner AV1" : "Eporner MP4",
      link: `https://www.eporner.com${fullPath}`,
      type: "mp4",
      quality: `${resLabel}p`,
      headers,
    });
  }
  if (!streams.length) throw new Error("Eporner: no download/stream links found");
  // h264 first (wider player support), then highest quality first
  streams.sort((a, b) => {
    const aAv1 = a.server.includes("AV1") ? 1 : 0;
    const bAv1 = b.server.includes("AV1") ? 1 : 0;
    if (aAv1 !== bAv1) return aAv1 - bAv1;
    return (parseInt(b.quality || "0") || 0) - (parseInt(a.quality || "0") || 0);
  });
  return streams;
};
