import { Stream, ProviderContext } from "../types";

const fetchText = async (
  axios: any,
  url: string,
  headers: any,
  signal?: AbortSignal,
  tries = 3
): Promise<string> => {
  let lastErr: any = null;
  for (let i = 0; i < tries; i++) {
    try {
      const res = await axios.get(url, { signal, headers, responseType: "text" });
      return typeof res.data === "string" ? res.data : String(res.data || "");
    } catch (e) {
      lastErr = e;
      if (signal?.aborted) break;
    }
  }
  throw lastErr || new Error(`RedTube: failed to fetch ${url}`);
};

const fetchJson = async (
  axios: any,
  url: string,
  headers: any,
  signal?: AbortSignal,
  tries = 3
): Promise<any> => {
  let lastErr: any = null;
  for (let i = 0; i < tries; i++) {
    try {
      const res = await axios.get(url, { signal, headers });
      return res.data;
    } catch (e) {
      lastErr = e;
      if (signal?.aborted) break;
    }
  }
  throw lastErr || new Error(`RedTube: failed to fetch ${url}`);
};

const extractDefs = (html: string): any[] | null => {
  const m = html.match(/"mediaDefinitions"\s*:\s*(\[[\s\S]*?\])\s*[,}]/);
  if (!m) return null;
  try {
    return JSON.parse(m[1].replace(/\\\//g, "/"));
  } catch {
    return null;
  }
};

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
  const idMatch = String(link).match(/(\d{5,})/);
  const videoId = idMatch ? idMatch[1] : "";

  // Source 1 (preferred): the lightweight embed page — different host,
  // far less likely to be connection-reset by ISP DPI than the main site.
  // Source 2: the full video page.
  const sources = [
    `https://embed.redtube.com/?id=${videoId}`,
    link,
    `https://www.redtube.com/${videoId}`,
  ];
  let defs: any[] | null = null;
  let lastErr: any = null;
  for (const src of sources) {
    if (!src || (defs && defs.length)) break;
    try {
      const html = await fetchText(axios, src, headers, signal, 2);
      defs = extractDefs(html);
    } catch (e) {
      lastErr = e;
    }
  }
  if (!defs || !defs.length) {
    throw lastErr || new Error("RedTube: mediaDefinitions not found");
  }

  const streams: Stream[] = [];
  for (const def of defs) {
    if (!def?.videoUrl) continue;
    const resolveUrl = def.videoUrl.startsWith("http")
      ? def.videoUrl
      : `https://www.redtube.com${def.videoUrl}`;
    try {
      const data = await fetchJson(axios, resolveUrl, headers, signal, 3);
      const items = Array.isArray(data) ? data : [];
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
  if (!streams.length) {
    throw new Error("RedTube: stream resolution failed (connection reset?)");
  }
  streams.sort((a, b) => {
    if (a.type !== b.type) return a.type === "mp4" ? -1 : 1;
    return (parseInt(b.quality || "0") || 0) - (parseInt(a.quality || "0") || 0);
  });
  return streams;
};
