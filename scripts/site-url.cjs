const url = new URL(process.env.SITE_URL || "https://fkr.dev/");
const prefix = url.pathname.replace(/\/$/, "");
if (url.protocol !== "https:" || url.username || url.password || url.search || url.hash ||
    !/^(?:\/[A-Za-z0-9._-]+)*$/.test(prefix)) throw Error("Invalid SITE_URL");
module.exports = { prefix, origin: url.origin, base: url.origin + prefix };
