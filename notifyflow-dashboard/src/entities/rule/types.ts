export type NodeOperator = 'AND' | 'OR' | 'NOT';
export type LeafOperator = 'EQ' | 'NEQ' | 'GT' | 'GTE' | 'LT' | 'LTE' | 'IN' | 'NOT_IN' | 'CONTAINS' | 'IS_NULL' | 'IS_NOT_NULL';

export interface ConditionNode {
  operator?: NodeOperator;
  conditions?: ConditionNode[];
  field?: string;
  op?: LeafOperator;
  value?: string | number | string[];
}

export interface Schedule {
  timezone: string;
  days: number[];
  from: string;
  until: string;
}

export interface RateLimit {
  max: number;
  per: string;
}

export interface Rule {
  id: string;
  name: string;
  eventType: string;
  conditions: ConditionNode | null;
  channelIds: string[];
  template: string;
  priority: number;
  active: boolean;
  schedule?: Schedule;
  rateLimit?: RateLimit;
}

export interface RuleFormData {
  name: string;
  eventType: string;
  conditions: ConditionNode | null;
  channelIds: string[];
  template: string;
  priority: number;
  schedule?: Schedule;
  rateLimit?: RateLimit;
}

export const OPERATORS: LeafOperator[] = ['EQ', 'NEQ', 'GT', 'GTE', 'LT', 'LTE', 'IN', 'NOT_IN', 'CONTAINS', 'IS_NULL', 'IS_NOT_NULL'];
