export type SupportEvent = "open" | "close" | "reopen";
export type SupportMessage = {
  id: string;
  text: string;
  at: number;
  from: "user" | "team";
  event?: SupportEvent;
};
export type SupportTicket = {
  id: string;
  updatedAt: number;
  closedAt?: number;
  messages: SupportMessage[];
};
export type SupportFeed = {
  staff: boolean;
  discordAvailable?: boolean;
  deliveryPending?: boolean;
  ticket?: SupportTicket;
  inbox?: { id: string; updatedAt: number }[];
};
