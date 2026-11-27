import { Info, ProviderContext } from "../types";

export const extractEpornerId = (link: string): string => {
  const m = String(link).match(/video-([A-Za-z0-9]{8,})|\/embed\/([A-Za-z0-9]{8,})/);
  return m ? m[1] || m[2] : "";
};

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios } = providerContext;
  const id = extractEpornerId(link);
  if (!id) throw new Error("Eporner: could not extract video id from link");
  const params = new URLSearchParams({
    id,
    thumbsize: "big",
    format: "json",
    fields: "categories,pornstars,quality",
  }).toString();
  const res = await axios.get(
    `https://www.eporner.com/api/v2/video/id/?${params}`
  );
  const video = res.data;
  if (!video?.id) throw new Error(`Eporner: no video with id ${id}`);
  const image = video.default_thumb?.src || video.thumbs?.[0]?.src || "";
  const tags: string[] = String(video.keywords || "")
    .split(",")
    .map((t: string) => t.trim())
    .filter(Boolean);
  const pageUrl = video.url?.startsWith("http")
    ? video.url
    : `https://www.eporner.com${video.url || `/video-${id}/`}`;
  return {
    title: String(video.title || "Eporner Video"),
    synopsis: tags.length ? `Keywords: ${tags.slice(0, 20).join(", ")}` : "",
    image,
    poster: image,
    imdbId: "",
    type: "movie",
    tags: tags.slice(0, 20),
    rating: video.rate ? String(video.rate) : undefined,
    linkList: [
      {
        title: "Watch",
        quality: "1080p",
        directLinks: [
          { title: String(video.title || "Watch"), link: pageUrl, type: "movie" },
        ],
      },
    ],
  };
};
