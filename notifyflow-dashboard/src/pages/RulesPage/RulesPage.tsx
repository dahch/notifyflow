import { useState } from 'react';
import { useRules, useCreateRule, useToggleRule, useDeleteRule } from '@features/rules/useRules';
import { ConditionBuilder } from './ConditionBuilder';
import { ConfirmDialog } from '@shared/ui/ConfirmDialog';
import type { Rule, RuleFormData, ConditionNode, NodeOperator } from '@entities/rule/types';

export function RulesPage() {
  const { data: rules, isLoading } = useRules();
  const createRule = useCreateRule();
  const toggleRule = useToggleRule();
  const deleteRule = useDeleteRule();

  const [showForm, setShowForm] = useState(false);
  const [deleteId, setDeleteId] = useState<string | null>(null);
  const [form, setForm] = useState<RuleFormData>({
    name: '', eventType: '', conditions: null, channelIds: [],
    template: '', priority: 0, schedule: undefined, rateLimit: undefined,
  });

  const handleCreate = () => {
    createRule.mutate(form, { onSuccess: () => { setShowForm(false); setForm({ name: '', eventType: '', conditions: null, channelIds: [], template: '', priority: 0 }); } });
  };

  if (isLoading) return <div className="animate-pulse space-y-3">{[...Array(4)].map((_, i) => <div key={i} className="h-16 bg-gray-200 rounded-xl" />)}</div>;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <h1 className="page-title">Routing Rules</h1>
        <button className="btn-primary" onClick={() => setShowForm(true)}>+ New Rule</button>
      </div>

      {showForm && (
        <div className="card space-y-4">
          <h2 className="section-title">Create Rule</h2>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="text-xs font-medium text-gray-500">Name</label>
              <input className="input-field" value={form.name} onChange={e => setForm(p => ({ ...p, name: e.target.value }))} />
            </div>
            <div>
              <label className="text-xs font-medium text-gray-500">Event Type</label>
              <input className="input-field" placeholder="payment.failed" value={form.eventType} onChange={e => setForm(p => ({ ...p, eventType: e.target.value }))} />
            </div>
            <div>
              <label className="text-xs font-medium text-gray-500">Priority</label>
              <input className="input-field" type="number" value={form.priority} onChange={e => setForm(p => ({ ...p, priority: Number(e.target.value) }))} />
            </div>
            <div>
              <label className="text-xs font-medium text-gray-500">Channel IDs (comma separated)</label>
              <input className="input-field" placeholder="uuid1, uuid2" value={form.channelIds.join(',')} onChange={e => setForm(p => ({ ...p, channelIds: e.target.value.split(',').map(s => s.trim()).filter(Boolean) }))} />
            </div>
          </div>
          <div>
            <label className="text-xs font-medium text-gray-500">Template</label>
            <textarea className="input-field" rows={2} placeholder='Payment of {{payload.amount}} {{payload.currency}} failed' value={form.template} onChange={e => setForm(p => ({ ...p, template: e.target.value }))} />
          </div>
          <ConditionBuilder
            value={form.conditions}
            onChange={(c) => setForm(p => ({ ...p, conditions: c }))}
          />
          <div className="flex gap-3 justify-end">
            <button className="btn-secondary" onClick={() => setShowForm(false)}>Cancel</button>
            <button className="btn-primary" onClick={handleCreate} disabled={!form.name || !form.eventType}>Create Rule</button>
          </div>
        </div>
      )}

      <div className="card">
        <table className="w-full text-sm">
          <thead>
            <tr className="border-b border-gray-100 text-left text-xs text-gray-500 uppercase">
              <th className="p-3">Name</th>
              <th className="p-3">Event Type</th>
              <th className="p-3">Priority</th>
              <th className="p-3">Status</th>
              <th className="p-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {(rules ?? []).map((rule: Rule) => (
              <tr key={rule.id} className="border-b border-gray-50 hover:bg-gray-50/50">
                <td className="p-3 font-medium">{rule.name}</td>
                <td className="p-3"><code className="text-[11px] bg-gray-100 dark:bg-gray-800 text-gray-700 dark:text-gray-200 px-2 py-1 rounded-md">{rule.eventType}</code></td>
                <td className="p-3">{rule.priority}</td>
                <td className="p-3">
                  <span className={`inline-flex px-2.5 py-1 rounded-full text-[11px] font-semibold border ${rule.active ? 'bg-emerald-50 dark:bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 border-emerald-200 dark:border-emerald-500/30' : 'bg-gray-50 dark:bg-gray-500/10 text-gray-500 dark:text-gray-400 border-gray-200 dark:border-gray-500/30'}`}>
                    {rule.active ? 'Active' : 'Inactive'}
                  </span>
                </td>
                <td className="p-3 text-right space-x-2">
                  <button className="text-xs text-primary-600 hover:underline" onClick={() => toggleRule.mutate(rule.id)}>
                    {rule.active ? 'Deactivate' : 'Activate'}
                  </button>
                  <button className="text-xs text-danger-500 hover:underline" onClick={() => setDeleteId(rule.id)}>Delete</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <ConfirmDialog
        open={!!deleteId}
        title="Delete Rule"
        message="This action cannot be undone."
        confirmLabel="Delete"
        onConfirm={() => { deleteRule.mutate(deleteId!); setDeleteId(null); }}
        onCancel={() => setDeleteId(null)}
      />
    </div>
  );
}
