import { useState } from 'react';
import { useLogs, useReplayNotification } from '@features/logs/useLogs';
import { StatusBadge } from '@shared/ui/StatusBadge';
import { JsonViewer } from '@shared/ui/JsonViewer';
import { Pagination } from '@shared/ui/Pagination';
import { formatDate } from '@shared/lib/utils';
import type { NotificationStatus, NotificationLog } from '@entities/notification/types';

export function LogsPage() {
  const [filter, setFilter] = useState({ page: 0, size: 20, status: '', eventType: '', sourcePlatform: '' });
  const { data, isLoading } = useLogs(filter);
  const replay = useReplayNotification();
  const [toast, setToast] = useState<{ msg: string; ok: boolean } | null>(null);

  const logs = data?.data ?? [];
  const total = data?.total ?? 0;

  const handleReplay = (id: string) => {
    replay.mutate(id, {
      onSuccess: () => setToast({ msg: 'Replay sent — processing...', ok: true }),
      onError: (err) => setToast({ msg: 'Replay failed: ' + err.message, ok: false }),
    });
    setTimeout(() => setToast(null), 4000);
  };

  return (
    <div className="space-y-6">
      <h1 className="page-title">Notification Logs</h1>

      {toast && (
        <div className={`p-3 rounded-lg text-sm flex justify-between ${toast.ok ? 'bg-green-50 text-green-800 border border-green-200' : 'bg-red-50 text-red-800 border border-red-200'}`}>
          <span>{toast.msg}</span>
          <button onClick={() => setToast(null)}>x</button>
        </div>
      )}

      <div className="flex gap-3 flex-wrap">
        <input className="input-field w-40" placeholder="Event Type" value={filter.eventType}
          onChange={e => setFilter(f => ({ ...f, eventType: e.target.value, page: 0 }))} />
        <select className="input-field w-36" value={filter.status} onChange={e => setFilter(f => ({ ...f, status: e.target.value, page: 0 }))}>
          <option value="">All statuses</option>
          <option value="SENT">Sent</option>
          <option value="FAILED">Failed</option>
          <option value="RETRYING">Retrying</option>
          <option value="DLQ">DLQ</option>
          <option value="SCHEDULED">Scheduled</option>
          <option value="DUPLICATE">Duplicate</option>
        </select>
        <input className="input-field w-40" placeholder="Source Platform" value={filter.sourcePlatform}
          onChange={e => setFilter(f => ({ ...f, sourcePlatform: e.target.value, page: 0 }))} />
      </div>

      {isLoading ? (
        <div className="animate-pulse space-y-2">{[...Array(5)].map((_, i) => <div key={i} className="h-12 bg-gray-200 rounded-lg" />)}</div>
      ) : (
        <div className="card overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-gray-100 text-left text-xs text-gray-500 uppercase">
                <th className="p-3">Event ID</th>
                <th className="p-3">Event Type</th>
                <th className="p-3">Source</th>
                <th className="p-3">Status</th>
                <th className="p-3">Attempt</th>
                <th className="p-3">Time</th>
                <th className="p-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {logs.map((log: NotificationLog) => (
                <LogRow key={log.id} log={log} onReplay={handleReplay} isReplaying={replay.isPending} />
              ))}
              {logs.length === 0 && (
                <tr><td colSpan={7} className="p-6 text-center text-gray-400">No notifications found</td></tr>
              )}
            </tbody>
          </table>
          <Pagination page={filter.page} size={filter.size} total={total} onPageChange={(p) => setFilter(f => ({ ...f, page: p }))} />
        </div>
      )}
    </div>
  );
}

function LogRow({ log, onReplay, isReplaying }: { log: NotificationLog; onReplay: (id: string) => void; isReplaying: boolean }) {
  const [expanded, setExpanded] = useState(false);
  const isReplayable = log.status === 'FAILED' || log.status === 'DLQ';

  return (
    <>
      <tr className="border-b border-gray-50 hover:bg-gray-50/50 cursor-pointer" onClick={() => setExpanded(!expanded)}>
        <td className="p-3 font-mono text-[11px]">{log.eventId}</td>
        <td className="p-3"><code className="text-[11px] bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-200 px-2 py-1 rounded-md">{log.eventType}</code></td>
        <td className="p-3 text-xs text-gray-500">{log.sourcePlatform ?? 'direct'}</td>
        <td className="p-3"><StatusBadge status={log.status} /></td>
        <td className="p-3 text-xs">{log.attempt}</td>
        <td className="p-3 text-xs text-gray-500">{formatDate(log.createdAt)}</td>
        <td className="p-3 text-right" onClick={e => e.stopPropagation()}>
          {isReplayable && (
            <button
              className="text-xs text-primary-600 hover:underline disabled:opacity-40 disabled:cursor-wait"
              onClick={() => onReplay(log.id)}
              disabled={isReplaying}
            >
              {isReplaying ? '...' : 'Replay'}
            </button>
          )}
        </td>
      </tr>
      {expanded && (
        <tr>
          <td colSpan={7} className="p-4 bg-gray-50 text-xs">
            <div className="space-y-2">
              {log.errorMessage && (
                <div className="bg-red-50 border border-red-200 text-red-800 rounded p-2">
                  <strong>Error:</strong> {log.errorMessage}
                </div>
              )}
              {log.payload && (
                <div>
                  <p className="font-medium text-gray-500 mb-1">Payload:</p>
                  <JsonViewer data={log.payload} initiallyExpanded />
                </div>
              )}
              {log.rawPayload && (
                <div>
                  <p className="font-medium text-gray-500 mb-1 mt-2">Raw Payload:</p>
                  <JsonViewer data={log.rawPayload} />
                </div>
              )}
            </div>
          </td>
        </tr>
      )}
    </>
  );
}
