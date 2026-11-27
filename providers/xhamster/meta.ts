import { Info, ProviderContext } from "../types";
import { parseInitials } from "./posts";

export const getMeta = async function ({
  link,
  providerContext,
}: {
  link: string;
  providerContext: ProviderContext;
}): Promise<Info> {
  const { axios, commonHeaders } = providerContext;
  const headers = { ...(commonHeaders || {}), Referer: "https://xhamster.com/" };
  const res = await axios.get(link, { headers, responseType: "text" });
  const html = typeof res.data === "string" ? res.data : String(res.data || "");
  const data = parseInitials(html);
  const model = data?.videoModel || {};
  const title = String(model.title || "xHamster Video");
  const image = model.thumbURL || model.previewThumbURL || "";
  const tags: string[] = [];
  const cats = model.categories || data?.videoModel?.categories || [];
  if (Array.isArray(cats)) {
    for (const c of cats) {
      const name = typeof c === "string" ? c : c?.name || c?.title;
      if (name) tags.push(String(name));
    }
  }
  return {
    title,
    synopsis: tags.length ? `Categories: ${tags.join(", ")}` : "",
    image,
    poster: image,
    imdbId: "",
    type: "movie",
    tags,
    linkList: [
      {
        title: "Watch",
        quality: "1080p",
        directLinks: [{ title, link, type: "movie" }],
      },
    ],
  };
};
