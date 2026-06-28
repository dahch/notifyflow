import { useState } from 'react';
import { OPERATORS, type ConditionNode, type NodeOperator, type LeafOperator } from '@entities/rule/types';

interface Props {
  value: ConditionNode | null;
  onChange: (node: ConditionNode | null) => void;
}

export function ConditionBuilder({ value, onChange }: Props) {
  const noop = () => {};

  const addLeaf = () => {
    const leaf: ConditionNode = { field: '', op: 'EQ', value: '' };
    if (!value) {
      onChange(leaf);
    } else if (value.operator) {
      onChange({ ...value, conditions: [...(value.conditions ?? []), leaf] });
    } else {
      onChange({ operator: 'AND', conditions: [value, leaf] });
    }
  };

  const addGroup = (op: NodeOperator) => {
    if (!value) {
      onChange({ operator: op, conditions: [] });
    } else if (value.operator) {
      onChange({ ...value, conditions: [...(value.conditions ?? []), { operator: op, conditions: [] }] });
    } else {
      onChange({ operator: op, conditions: [value] });
    }
  };

  const removeSelf = () => onChange(null);

  const removeChild = (index: number) => {
    if (!value?.conditions) return;
    const conditions = value.conditions.filter((_, i) => i !== index);
    if (conditions.length === 0) {
      onChange(null);
    } else if (conditions.length === 1 && value.operator !== 'NOT') {
      onChange(conditions[0]!);
    } else {
      onChange({ ...value, conditions });
    }
  };

  const updateChild = (index: number, child: ConditionNode | null) => {
    if (!value?.conditions) return;
    if (child === null) {
      removeChild(index);
      return;
    }
    const conditions = [...value.conditions];
    conditions[index] = child;
    onChange({ ...value, conditions });
  };

  const toggleOperator = () => {
    if (!value?.operator) return;
    const next: NodeOperator = value.operator === 'AND' ? 'OR' : value.operator === 'OR' ? 'NOT' : 'AND';
    onChange({ ...value, operator: next });
  };

  const updateLeafField = (field: Partial<ConditionNode>) => {
    if (!value) return;
    onChange({ ...value, ...field });
  };

  // ── No conditions ──
  if (!value || (value.field === undefined && !value.operator)) {
    return (
      <div className="border border-dashed border-gray-300 rounded-lg p-4 space-y-2">
        <p className="text-xs text-gray-400">No conditions — rule matches all events</p>
        <div className="flex gap-2 flex-wrap">
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={addLeaf}>+ Add condition</button>
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={() => addGroup('AND')}>+ Add AND group</button>
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={() => addGroup('OR')}>+ Add OR group</button>
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={() => onChange({ operator: 'NOT', conditions: [] })}>+ Add NOT group</button>
        </div>
      </div>
    );
  }

  // ── Leaf ──
  if (value.field !== undefined) {
    return (
      <div className="flex items-center gap-2 flex-wrap">
        <input className="input-field w-36 text-xs" placeholder="field" value={value.field} onChange={e => updateLeafField({ field: e.target.value })} />
        <select className="input-field w-28 text-xs" value={value.op ?? 'EQ'} onChange={e => updateLeafField({ op: e.target.value as LeafOperator })}>
          {OPERATORS.map(op => <option key={op} value={op}>{op}</option>)}
        </select>
        <input className="input-field w-32 text-xs" placeholder="value" value={String(value.value ?? '')} onChange={e => updateLeafField({ value: e.target.value })} />
        <div className="flex gap-1 ml-1">
          <button type="button" className="text-xs text-primary-600 hover:underline px-1" onClick={addLeaf} title="Add sibling (AND)">+</button>
          <button type="button" className="text-xs text-primary-600 hover:underline px-1" onClick={() => addGroup('AND')} title="Wrap in AND">AND</button>
          <button type="button" className="text-xs text-primary-600 hover:underline px-1" onClick={() => addGroup('OR')} title="Wrap in OR">OR</button>
          <button type="button" className="text-xs text-red-400 hover:text-red-600 px-1" onClick={removeSelf} title="Remove">x</button>
        </div>
      </div>
    );
  }

  // ── Group (AND / OR / NOT) ──
  return (
    <div className="border border-gray-200 rounded-lg p-3">
      <div className="flex items-center gap-2 mb-2">
        <button type="button" className="text-xs bg-gray-100 px-2 py-0.5 rounded font-mono font-bold hover:bg-gray-200" onClick={toggleOperator}>
          {value.operator}
        </button>
        {(value.operator === 'AND' || value.operator === 'OR') && (
          <span className="text-xs text-gray-400">group ({value.conditions?.length ?? 0})</span>
        )}
        {value.operator === 'NOT' && (
          <span className="text-xs text-gray-400">negation</span>
        )}
        <div className="flex-1" />
        <div className="flex gap-2">
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={addLeaf}>+ condition</button>
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={() => addGroup('AND')}>+ AND</button>
          <button type="button" className="text-xs text-primary-600 hover:underline" onClick={() => addGroup('OR')}>+ OR</button>
          <button type="button" className="text-xs text-danger-500 hover:underline" onClick={removeSelf}>clear</button>
        </div>
      </div>
      <div className="space-y-2 ml-2">
        {(value.conditions ?? []).map((child, i) => (
          <div key={i} className="flex items-start gap-2">
            <div className="flex-1">
              <ConditionBuilder
                value={child}
                onChange={(updated) => updateChild(i, updated)}
              />
            </div>
            <button type="button" className="text-red-400 hover:text-red-600 text-xs mt-1.5" onClick={() => removeChild(i)} title="Remove child">x</button>
          </div>
        ))}
        {(value.conditions ?? []).length === 0 && (
          <p className="text-xs text-gray-400 italic py-1">Empty group — add conditions or clear</p>
        )}
      </div>
    </div>
  );
}
