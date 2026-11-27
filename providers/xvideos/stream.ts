import { Stream, ProviderContext } from "../types";
import { setter } from "./meta";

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
  const headers = { ...(commonHeaders || {}), Referer: "https://www.xvideos.com/" };
  let html = "";
  let lastErr: any = null;
  for (let i = 0; i < 3 && !html; i++) {
    try {
      const res = await axios.get(link, { signal, headers, responseType: "text" });
      html = typeof res.data === "string" ? res.data : String(res.data || "");
    } catch (e) {
      lastErr = e;
    }
  }
  if (!html) throw lastErr || new Error("XVideos: failed to load video page");
  const streams: Stream[] = [];
  const hls = setter(html, "setVideoHLS");
  if (hls) {
    streams.push({ server: "XVideos HLS", link: hls, type: "m3u8", headers });
  }
  const addMp4 = (url: string, label: string) => {
    if (!url) return;
    const q = url.match(/_(\d{3,4})p/i);
    streams.push({
      server: `XVideos MP4 ${label}`,
      link: url,
      type: "mp4",
      quality: q ? `${q[1]}p` : undefined,
      headers,
    });
  };
  addMp4(setter(html, "setVideoUrlHigh"), "High");
  addMp4(setter(html, "setVideoUrlLow"), "Low");
  if (!streams.length) throw new Error("XVideos: no streams found on video page");
  return streams;
};
