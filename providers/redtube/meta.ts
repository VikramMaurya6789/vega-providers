import { Info, ProviderContext } from "../types";

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios } = providerContext;
  const idMatch = String(link).match(/(\d{5,})/);
  const videoId = idMatch ? idMatch[1] : "";
  const pageUrl = `https://www.redtube.com/${videoId}`;
  const query = new URLSearchParams({
    data: "redtube.Videos.getVideoById",
    output: "json",
    video_id: videoId,
    thumbsize: "all",
  }).toString();
  const res = await axios.get(`https://api.redtube.com/?${query}`);
  const video = res.data?.video;
  if (!video || res.data?.code) {
    throw new Error(`RedTube: no video with id ${videoId}`);
  }
  const thumbs = Array.isArray(video.thumbs) ? video.thumbs : [];
  const biggest = thumbs
    .slice()
    .sort((a: any, b: any) => (b.width || 0) - (a.width || 0))[0];
  const image = biggest?.src || video.default_thumb || video.thumb || "";
  const tags: string[] = Array.isArray(video.tags)
    ? video.tags.map((t: any) => (typeof t === "string" ? t : t?.name)).filter(Boolean)
    : [];
  return {
    title: String(video.title || "RedTube Video"),
    synopsis: tags.length ? `Tags: ${tags.join(", ")}` : "",
    image,
    poster: image,
    imdbId: "",
    type: "movie",
    tags,
    rating: video.rating ? String(video.rating) : undefined,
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
