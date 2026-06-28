export type NotificationStatus = 'PENDING' | 'SENT' | 'FAILED' | 'RETRYING' | 'SCHEDULED' | 'DUPLICATE' | 'DLQ';

export interface NotificationLog {
  id: string;
  eventId: string;
  eventType: string;
  sourcePlatform: string | null;
  channelId: string | null;
  status: NotificationStatus;
  attempt: number;
  errorMessage: string | null;
  dispatchedAt: string | null;
  createdAt: string;
  payload?: Record<string, unknown>;
  rawPayload?: Record<string, unknown>;
}

export interface PaginatedResponse<T> {
  data: T[];
  total: number;
  page: number;
  size: number;
}

export const STATUS_COLORS: Record<NotificationStatus, string> = {
  SENT: 'bg-green-100 text-green-800',
  PENDING: 'bg-yellow-100 text-yellow-800',
  FAILED: 'bg-red-100 text-red-800',
  RETRYING: 'bg-orange-100 text-orange-800',
  SCHEDULED: 'bg-blue-100 text-blue-800',
  DUPLICATE: 'bg-gray-100 text-gray-600',
  DLQ: 'bg-purple-100 text-purple-800',
};
