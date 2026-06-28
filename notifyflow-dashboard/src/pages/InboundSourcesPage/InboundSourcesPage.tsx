import { useState } from 'react';
import { useInboundSources, useCreateInboundSource, useDeleteInboundSource, useRotateSecret } from '@features/inboundSources/useInboundSources';
import { ConfirmDialog } from '@shared/ui/ConfirmDialog';
import { INBOUND_PLATFORMS, PLATFORM_FIELDS, type InboundPlatform, type InboundSourceFormData } from '@entities/inboundSource/types';

export function InboundSourcesPage() {
  const { data: sources, isLoading } = useInboundSources();
  const createSource = useCreateInboundSource();
  const deleteSource = useDeleteInboundSource();
  const rotateSecret = useRotateSecret();

  const [showForm, setShowForm] = useState(false);
  const [deleteId, setDeleteId] = useState<string | null>(null);
  const [form, setForm] = useState<InboundSourceFormData>({ name: '', platform: 'stripe', config: {} });

  const fields = PLATFORM_FIELDS[form.platform] ?? [];

  const handleCreate = () => {
    createSource.mutate(form, { onSuccess: () => { setShowForm(false); setForm({ name: '', platform: 'stripe', config: {} }); } });
  };

  const webhookUrl = (platform: string) => `${window.location.origin}/api/v1/inbound/${platform}`;

  if (isLoading) return <div className="animate-pulse space-y-3">{[...Array(3)].map((_, i) => <div key={i} className="h-16 bg-gray-200 rounded-xl" />)}</div>;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="page-title">Inbound Sources</h1>
        <button className="btn-primary" onClick={() => setShowForm(true)}>+ New Source</button>
      </div>

      {showForm && (
        <div className="card space-y-4">
          <h2 className="section-title">Register Inbound Source</h2>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="text-xs font-medium text-gray-500">Name</label>
              <input className="input-field" value={form.name} onChange={e => setForm(p => ({ ...p, name: e.target.value }))} />
            </div>
            <div>
              <label className="text-xs font-medium text-gray-500">Platform</label>
              <select className="input-field" value={form.platform} onChange={e => setForm(p => ({ ...p, platform: e.target.value as InboundPlatform, config: {} }))}>
                {INBOUND_PLATFORMS.map(p => <option key={p} value={p}>{p}</option>)}
              </select>
            </div>
          </div>
          {fields.length > 0 && (
            <div className="grid grid-cols-2 gap-3 pt-2">
              {fields.map(f => (
                <div key={f.key}>
                  <label className="text-xs font-medium text-gray-500">{f.label}</label>
                  <input className="input-field" type={f.type} placeholder={f.placeholder}
                    value={form.config[f.key] ?? ''} onChange={e => setForm(p => ({ ...p, config: { ...p.config, [f.key]: e.target.value } }))} />
                </div>
              ))}
            </div>
          )}
          <div className="flex gap-3 justify-end">
            <button className="btn-secondary" onClick={() => setShowForm(false)}>Cancel</button>
            <button className="btn-primary" onClick={handleCreate} disabled={!form.name}>Register</button>
          </div>
        </div>
      )}

      <div className="card">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-gray-100 text-left text-xs text-gray-500 uppercase">
              <th className="p-3">Name</th>
              <th className="p-3">Platform</th>
              <th className="p-3">Webhook URL</th>
              <th className="p-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {(sources ?? []).map(src => (
              <tr key={src.id} className="border-b border-gray-50 hover:bg-gray-50/50">
                <td className="p-3 font-medium">{src.name}</td>
                <td className="p-3"><span className="inline-flex items-center gap-1.5 text-[11px] font-semibold bg-brand-50 dark:bg-brand-500/10 text-brand-700 dark:text-brand-300 px-2.5 py-1 rounded-full border border-brand-200 dark:border-brand-500/20">{src.platform}</span></td>
                <td className="p-3">
                  <code className="text-xs text-primary-600 bg-primary-50 px-2 py-1 rounded select-all">{webhookUrl(src.platform)}</code>
                </td>
                <td className="p-3 text-right space-x-2">
                  <button className="text-xs text-primary-600 hover:underline" onClick={() => {
                    navigator.clipboard.writeText(webhookUrl(src.platform));
                  }}>Copy URL</button>
                  <button className="text-xs text-warning-700 hover:underline" onClick={() => rotateSecret.mutate(src.id)}>Rotate Secret</button>
                  <button className="text-xs text-danger-500 hover:underline" onClick={() => setDeleteId(src.id)}>Delete</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <ConfirmDialog
        open={!!deleteId}
        title="Delete Inbound Source"
        message="This will stop receiving webhooks from this platform."
        confirmLabel="Delete"
        onConfirm={() => { deleteSource.mutate(deleteId!); setDeleteId(null); }}
        onCancel={() => setDeleteId(null)}
      />
    </div>
  );
}
