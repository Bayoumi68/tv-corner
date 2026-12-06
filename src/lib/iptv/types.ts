export type ChannelKind = "live" | "vod";

export type RawChannel = {
  id: string;
  name: string;
  group: string;
  logo?: string;
  url: string;
  number?: number;
  kind: ChannelKind;
};

export type XtreamConn = {
  kind: "xtream";
  server: string;
  username: string;
  password: string;
};

export type M3uConn = {
  kind: "m3u";
  url: string;
};

export type Connection = XtreamConn | M3uConn;

export type PullResult = {
  channels: RawChannel[];
  title: string;
  truncated: boolean;
};

export const CHANNEL_CAP = 15000;
