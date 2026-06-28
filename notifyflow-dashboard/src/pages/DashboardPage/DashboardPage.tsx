import { BarChart, Bar, LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, PieChart, Pie, Cell } from 'recharts';
import { useMetrics } from '@features/metrics/useMetrics';
import { Mail, CheckCircle, Settings, AlertTriangle } from 'lucide-react';
import type { ReactNode } from 'react';

const COLORS = ['#3b82f6', '#22c55e', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899'];

export function DashboardPage() {
  const { data, isLoading } = useMetrics();

  if (isLoading) {
    return <div className="space-y-6 animate-pulse">
      <div className="grid grid-cols-4 gap-4">{[...Array(4)].map((_, i) => <div key={i} className="h-24 bg-gray-200 rounded-xl" />)}</div>
      <div className="h-64 bg-gray-200 rounded-xl" />
    </div>;
  }

  const metrics = data ?? { eventsToday: 0, eventsYesterday: 0, deliveryRate: 0, timeline: [], topEventTypes: [], bySource: [], byChannel: [], activeRules: 0, dlqItems: 0 };

  return (
    <div className="space-y-6">
      <h1 className="page-title">Dashboard</h1>

      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 md:gap-4">
        <MetricCard icon={<Mail size={22} />} title="Events Today" value={metrics.eventsToday} change={metrics.eventsYesterday > 0 ? ((metrics.eventsToday - metrics.eventsYesterday) / metrics.eventsYesterday * 100).toFixed(0) + '%' : undefined} />
        <MetricCard icon={<CheckCircle size={22} />} title="Delivery Rate" value={metrics.deliveryRate.toFixed(1) + '%'} />
        <MetricCard icon={<Settings size={22} />} title="Active Rules" value={metrics.activeRules ?? 0} />
        <MetricCard icon={<AlertTriangle size={22} />} title="DLQ Items" value={metrics.dlqItems ?? 0} />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="card">
          <h2 className="section-title">24h Notification Timeline</h2>
          <ResponsiveContainer width="100%" height={250}>
            <LineChart data={metrics.timeline}>
              <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
              <XAxis dataKey="time" fontSize={11} tickLine={false} />
              <YAxis fontSize={11} tickLine={false} />
              <Tooltip />
              <Line type="monotone" dataKey="count" stroke="#3b82f6" strokeWidth={2} dot={false} />
            </LineChart>
          </ResponsiveContainer>
        </div>

        <div className="card">
          <h2 className="section-title">Top 5 Event Types</h2>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={metrics.topEventTypes} layout="vertical">
              <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
              <XAxis type="number" fontSize={11} tickLine={false} />
              <YAxis dataKey="eventType" type="category" fontSize={11} width={120} tickLine={false} />
              <Tooltip />
              <Bar dataKey="count" fill="#3b82f6" radius={[0, 4, 4, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>

        <div className="card">
          <h2 className="section-title">Events by Source</h2>
          <ResponsiveContainer width="100%" height={250}>
            <PieChart>
              <Pie data={metrics.bySource} dataKey="count" nameKey="source" cx="50%" cy="50%" outerRadius={90} label>
                {metrics.bySource.map((_, i) => <Cell key={i} fill={COLORS[i % COLORS.length]} />)}
              </Pie>
              <Tooltip />
            </PieChart>
          </ResponsiveContainer>
        </div>

        <div className="card">
          <h2 className="section-title">Delivery by Channel</h2>
          <ResponsiveContainer width="100%" height={250}>
            <BarChart data={metrics.byChannel}>
              <CartesianGrid strokeDasharray="3 3" stroke="#f0f0f0" />
              <XAxis dataKey="channelType" fontSize={11} tickLine={false} />
              <YAxis fontSize={11} tickLine={false} />
              <Tooltip />
              <Bar dataKey="sent" fill="#22c55e" radius={[4, 4, 0, 0]} />
              <Bar dataKey="failed" fill="#ef4444" radius={[4, 4, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}

function MetricCard({ title, value, change, icon }: { title: string; value: string | number; change?: string; icon?: ReactNode }) {
  return (
    <div className="card group hover:shadow-glow-sm transition-shadow duration-300">
      <div className="flex items-start justify-between mb-3">
        <span className="text-brand-500 dark:text-brand-400">{icon}</span>
        {change && <span className={`text-xs font-medium px-2 py-0.5 rounded-full ${change.startsWith('-') ? 'bg-red-50 dark:bg-red-500/10 text-red-600 dark:text-red-400' : 'bg-green-50 dark:bg-green-500/10 text-green-600 dark:text-green-400'}`}>{change}</span>}
      </div>
      <p className="metric-value">{value}</p>
      <p className="metric-label mt-1">{title}</p>
    </div>
  );
}
