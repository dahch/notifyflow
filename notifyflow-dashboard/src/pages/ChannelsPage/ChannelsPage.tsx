import { useState } from 'react';
import { useChannels, useCreateChannel, useDeleteChannel, useTestChannel } from '@features/channels/useChannels';
import { ConfirmDialog } from '@shared/ui/ConfirmDialog';
import { CHANNEL_TYPES, CHANNEL_TYPE_FIELDS, EMAIL_PROVIDERS, EMAIL_PROVIDER_FIELDS, type ChannelType, type EmailProvider, type ChannelFormData } from '@entities/channel/types';

export function ChannelsPage() {
  const { data: channels, isLoading } = useChannels();
  const createChannel = useCreateChannel();
  const deleteChannel = useDeleteChannel();
  const testChannel = useTestChannel();

  const [showForm, setShowForm] = useState(false);
  const [deleteId, setDeleteId] = useState<string | null>(null);
  const [testResult, setTestResult] = useState<string | null>(null);
  const [form, setForm] = useState<ChannelFormData>({ name: '', type: 'EMAIL', provider: 'sendgrid', config: {} });

  const updateConfig = (key: string, value: string) => {
    setForm(p => ({ ...p, config: { ...p.config, [key]: value } }));
  };

  const fields = form.type === 'EMAIL'
    ? EMAIL_PROVIDER_FIELDS[form.provider as EmailProvider] ?? []
    : CHANNEL_TYPE_FIELDS[form.type as Exclude<ChannelType, 'EMAIL'>] ?? [];

  const handleCreate = () => {
    createChannel.mutate(form, {
      onSuccess: () => {
        setShowForm(false);
        setForm({ name: '', type: 'EMAIL', provider: 'sendgrid', config: {} });
      },
    });
  };

  if (isLoading) return <div className="animate-pulse space-y-3">{[...Array(3)].map((_, i) => <div key={i} className="h-16 bg-gray-200 rounded-xl" />)}</div>;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="page-title">Channels</h1>
        <button className="btn-primary" onClick={() => setShowForm(true)}>+ New Channel</button>
      </div>

      {testResult && (
        <div className="bg-green-50 border border-green-200 text-green-800 rounded-lg p-3 text-sm flex justify-between">
          <span>{testResult}</span>
          <button onClick={() => setTestResult(null)}>✕</button>
        </div>
      )}

      {showForm && (
        <div className="card space-y-4">
          <h2 className="section-title">Create Channel</h2>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="text-xs font-medium text-gray-500">Name</label>
              <input className="input-field" value={form.name} onChange={e => setForm(p => ({ ...p, name: e.target.value }))} />
            </div>
            <div>
              <label className="text-xs font-medium text-gray-500">Type</label>
              <select className="input-field" value={form.type} onChange={e => {
                const newType = e.target.value as ChannelType;
                setForm(p => ({ ...p, type: newType, provider: newType === 'EMAIL' ? 'sendgrid' : null, config: {} }));
              }}>
                {CHANNEL_TYPES.map(t => <option key={t} value={t}>{t}</option>)}
              </select>
            </div>
            {form.type === 'EMAIL' && (
              <div>
                <label className="text-xs font-medium text-gray-500">Provider</label>
                <select className="input-field" value={form.provider ?? 'sendgrid'} onChange={e => setForm(p => ({ ...p, provider: e.target.value, config: {} }))}>
                  {EMAIL_PROVIDERS.map(p => <option key={p} value={p}>{p}</option>)}
                </select>
              </div>
            )}
          </div>
          {fields.length > 0 && (
            <div className="grid grid-cols-2 gap-3 pt-2">
              {fields.map(f => (
                <div key={f.key}>
                  <label className="text-xs font-medium text-gray-500">{f.label}</label>
                  <input
                    className="input-field"
                    type={f.type}
                    placeholder={f.placeholder}
                    value={form.config[f.key] ?? ''}
                    onChange={e => updateConfig(f.key, e.target.value)}
                  />
                </div>
              ))}
            </div>
          )}
          <div className="flex gap-3 justify-end">
            <button className="btn-secondary" onClick={() => setShowForm(false)}>Cancel</button>
            <button className="btn-primary" onClick={handleCreate} disabled={!form.name}>Create</button>
          </div>
        </div>
      )}

      <div className="card">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-gray-100 text-left text-xs text-gray-500 uppercase">
              <th className="p-3">Name</th>
              <th className="p-3">Type</th>
              <th className="p-3">Provider</th>
              <th className="p-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {(channels ?? []).map(ch => (
              <tr key={ch.id} className="border-b border-gray-50 hover:bg-gray-50/50">
                <td className="p-3 font-medium">{ch.name}</td>
                <td className="p-3"><span className="inline-flex items-center gap-1.5 text-[11px] font-semibold bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-200 px-2.5 py-1 rounded-full border border-gray-200 dark:border-gray-700">{ch.type}</span></td>
                <td className="p-3"><span className="text-xs text-gray-500 dark:text-gray-400">{ch.provider ?? '—'}</span></td>
                <td className="p-3 text-right space-x-2">
                  <button
                    className="text-xs text-primary-600 hover:underline"
                    onClick={() => testChannel.mutate(ch.id, { onSuccess: (r) => setTestResult(r.message) })}
                    disabled={testChannel.isPending}
                  >
                    Test
                  </button>
                  <button className="text-xs text-danger-500 hover:underline" onClick={() => setDeleteId(ch.id)}>Delete</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <ConfirmDialog
        open={!!deleteId}
        title="Delete Channel"
        message="This channel configuration will be permanently removed."
        confirmLabel="Delete"
        onConfirm={() => { deleteChannel.mutate(deleteId!); setDeleteId(null); }}
        onCancel={() => setDeleteId(null)}
      />
    </div>
  );
}
