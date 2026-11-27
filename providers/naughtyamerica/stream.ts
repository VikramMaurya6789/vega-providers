import { Stream, ProviderContext } from "../types";
import { fetchHtml } from "./posts";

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
  const headers = { ...(commonHeaders || {}), Referer: "https://www.naughtyamerica.com/" };
  const html = await fetchHtml(axios, link, headers, signal);
  const unescaped = html.replace(/\\\//g, "/");
  const streams: Stream[] = [];
  const hls = unescaped.match(/https:\/\/abr2\.naughtycdn\.com\/[^"'\s]*?master\.m3u8/);
  if (hls) {
    streams.push({ server: "NA Trailer HLS", link: hls[0], type: "m3u8", headers });
  }
  const vr = unescaped.match(/https:\/\/videos\.naughtycdn\.com\/[^"'\s]*?teaser[^"'\s]*?\.mp4/);
  if (vr) {
    streams.push({ server: "NA VR Teaser", link: vr[0], type: "mp4", headers });
  }
  if (!streams.length) throw new Error("NaughtyAmerica: trailer not found on scene page");
  return streams;
};
