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
  const headers = { ...(commonHeaders || {}), Referer: "https://xhamster.com/" };
  const res = await axios.get(link, { signal, headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const m = html.match(/https:(?:\\\/|\/)[^\s"'<>]+?\.m3u8[^\s"'<>]*/i);
  if (!m) throw new Error("xHamster: no m3u8 found on video page");
  const masterAv1 = m[0].replace(/\\\//g, "/");
  const masterH264 = masterAv1.replace(/\.av1\./i, ".h264.");

  const streams: Stream[] = [];

  // Per-quality playlists first, highest quality (2160p/4K) at the top.
  const multiMatch = masterH264.match(/multi=([^/]+)\//);
  if (multiMatch && masterH264.includes("_TPL_")) {
    const variants = multiMatch[1].split(",").filter(Boolean);
    const qualities: string[] = [];
    for (const variant of variants) {
      const qMatch = variant.match(/:(\d+p):?$/);
      if (qMatch && qMatch[1] !== "144p" && qMatch[1] !== "240p") {
        qualities.push(qMatch[1]);
      }
    }
    qualities.sort((a, b) => parseInt(b) - parseInt(a));
    for (const q of qualities) {
      streams.push({
        server: `xHamster H264 ${q}`,
        link: masterH264.replace("_TPL_", q),
        type: "m3u8",
        quality: q,
        headers,
      });
    }
  }

  // Auto-quality master playlists after the explicit qualities.
  streams.push({
    server: "xHamster H264 (Auto)",
    link: masterH264,
    type: "m3u8",
    headers,
  });
  if (masterAv1 !== masterH264) {
    streams.push({
      server: "xHamster AV1 (Auto)",
      link: masterAv1,
      type: "m3u8",
      headers,
    });
  }
  return streams;
};
