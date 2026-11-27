import { Stream, ProviderContext } from "../types";
import { flashvar } from "./meta";

const KEYS = ["video_url", "video_alt_url", "video_alt_url2", "video_alt_url3"];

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
  const headers = { ...(commonHeaders || {}), Referer: link };

  // 1) Fetch the video page IN THIS SESSION and keep its cookies:
  //    the get_file URLs are session-bound (bare requests return 410).
  const pageRes = await axios.get(link, { signal, headers, responseType: "text" });
  const html =
    typeof pageRes.data === "string" ? pageRes.data : String(pageRes.data || "");
  const setCookie = pageRes.headers?.["set-cookie"];
  const cookieHeader = Array.isArray(setCookie)
    ? setCookie.map((c: string) => c.split(";")[0]).join("; ")
    : "";
  const sessionHeaders = cookieHeader
    ? { ...headers, Cookie: cookieHeader }
    : headers;

  // 2) Extract the quality ladder from flashvars.
  const ladder: { url: string; quality: string }[] = [];
  for (const key of KEYS) {
    const url = flashvar(html, key);
    if (!url) continue;
    const text = flashvar(html, `${key}_text`);
    let quality = "";
    const qm = text.match(/(\d{3,4})p/i);
    if (qm) quality = `${qm[1]}p`;
    else if (/4k/i.test(text) || key === "video_alt_url3") quality = "2160p";
    ladder.push({ url, quality });
  }
  if (!ladder.length) throw new Error("PornTrex: no video files in flashvars");

  // 3) Resolve each get_file redirect inside the session to the signed CDN
  //    URL. If resolution fails, hand the player the get_file URL with the
  //    session headers — it can follow the redirect itself.
  const streams: Stream[] = [];
  for (const item of ladder) {
    let finalUrl = "";
    try {
      const r = await axios.get(item.url, {
        signal,
        headers: sessionHeaders,
        maxRedirects: 0,
        validateStatus: () => true,
        responseType: "text",
      });
      finalUrl =
        r.headers?.location ||
        r.request?.res?.responseUrl ||
        r.request?.responseURL ||
        "";
    } catch (e: any) {
      finalUrl =
        e?.response?.headers?.location ||
        e?.request?.res?.responseUrl ||
        e?.request?.responseURL ||
        "";
    }
    if (finalUrl && finalUrl !== item.url) {
      streams.push({
        server: "PornTrex MP4",
        link: finalUrl,
        type: "mp4",
        quality: item.quality || undefined,
        headers,
      });
    } else {
      streams.push({
        server: "PornTrex MP4",
        link: item.url,
        type: "mp4",
        quality: item.quality || undefined,
        headers: sessionHeaders,
      });
    }
  }
  streams.sort(
    (a, b) => (parseInt(b.quality || "0") || 0) - (parseInt(a.quality || "0") || 0)
  );
  return streams;
};
