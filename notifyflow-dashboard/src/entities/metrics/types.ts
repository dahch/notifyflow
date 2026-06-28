export interface DashboardMetrics {
  eventsToday: number;
  eventsYesterday: number;
  deliveryRate: number;
  timeline: Array<{ time: string; count: number }>;
  topEventTypes: Array<{ eventType: string; count: number }>;
  bySource: Array<{ source: string; count: number }>;
  byChannel: Array<{ channelType: string; sent: number; failed: number }>;
}
