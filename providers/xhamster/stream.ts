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
  const streams: Stream[] = [
    { server: "xHamster H264", link: masterH264, type: "m3u8", quality: "1080p", headers },
  ];
  if (masterAv1 !== masterH264) {
    streams.push({
      server: "xHamster AV1",
      link: masterAv1,
      type: "m3u8",
      quality: "1080p",
      headers,
    });
  }
  // Expand per-quality playlists from the multi= template list when present
  const multiMatch = masterH264.match(/multi=([^/]+)\//);
  if (multiMatch && masterH264.includes("_TPL_")) {
    const variants = multiMatch[1].split(",").filter(Boolean);
    for (const variant of variants) {
      const qMatch = variant.match(/:(\d+p):?$/);
      if (!qMatch) continue;
      const q = qMatch[1];
      if (q === "144p" || q === "240p") continue;
      streams.push({
        server: `xHamster H264 ${q}`,
        link: masterH264.replace("_TPL_", q),
        type: "m3u8",
        quality: q,
        headers,
      });
    }
  }
  return streams;
};
