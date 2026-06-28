export type ChannelType = 'EMAIL' | 'WEBHOOK' | 'SLACK' | 'TEAMS' | 'DISCORD' | 'SMS';
export type EmailProvider = 'sendgrid' | 'ses' | 'smtp' | 'mailgun';

export interface Channel {
  id: string;
  name: string;
  type: ChannelType;
  provider: string | null;
  config: Record<string, string>;
  active: boolean;
}

export interface ChannelFormData {
  name: string;
  type: ChannelType;
  provider: string | null;
  config: Record<string, string>;
}

export const CHANNEL_TYPES: ChannelType[] = ['EMAIL', 'WEBHOOK', 'SLACK', 'TEAMS', 'DISCORD', 'SMS'];

export const EMAIL_PROVIDERS: EmailProvider[] = ['sendgrid', 'ses', 'smtp', 'mailgun'];

export const EMAIL_PROVIDER_FIELDS: Record<EmailProvider, Array<{ key: string; label: string; type: string; placeholder: string }>> = {
  sendgrid: [
    { key: 'apiKey', label: 'API Key', type: 'password', placeholder: 'SG.xxx' },
    { key: 'fromEmail', label: 'From Email', type: 'email', placeholder: 'no-reply@acme.com' },
    { key: 'fromName', label: 'From Name', type: 'text', placeholder: 'Acme' },
  ],
  ses: [
    { key: 'region', label: 'AWS Region', type: 'text', placeholder: 'eu-west-1' },
    { key: 'fromEmail', label: 'From Email', type: 'email', placeholder: 'no-reply@acme.com' },
  ],
  smtp: [
    { key: 'host', label: 'SMTP Host', type: 'text', placeholder: 'smtp.example.com' },
    { key: 'port', label: 'Port', type: 'number', placeholder: '587' },
    { key: 'username', label: 'Username', type: 'text', placeholder: 'user' },
    { key: 'password', label: 'Password', type: 'password', placeholder: 'password' },
    { key: 'fromEmail', label: 'From Email', type: 'email', placeholder: 'no-reply@acme.com' },
  ],
  mailgun: [
    { key: 'apiKey', label: 'API Key', type: 'password', placeholder: 'key-xxx' },
    { key: 'domain', label: 'Domain', type: 'text', placeholder: 'mg.acme.com' },
  ],
};

export const CHANNEL_TYPE_FIELDS: Record<Exclude<ChannelType, 'EMAIL'>, Array<{ key: string; label: string; type: string; placeholder: string }>> = {
  WEBHOOK: [
    { key: 'url', label: 'Webhook URL', type: 'url', placeholder: 'https://crm.acme.com/hooks' },
    { key: 'method', label: 'HTTP Method', type: 'text', placeholder: 'POST' },
    { key: 'signingSecret', label: 'Signing Secret', type: 'password', placeholder: 'whsec_xxx' },
  ],
  SLACK: [
    { key: 'webhookUrl', label: 'Webhook URL', type: 'url', placeholder: 'https://hooks.slack.com/services/...' },
  ],
  TEAMS: [
    { key: 'webhookUrl', label: 'Webhook URL', type: 'url', placeholder: 'https://acme.webhook.office.com/...' },
  ],
  DISCORD: [
    { key: 'webhookUrl', label: 'Webhook URL', type: 'url', placeholder: 'https://discord.com/api/webhooks/...' },
  ],
  SMS: [
    { key: 'accountSid', label: 'Account SID', type: 'text', placeholder: 'ACxxx' },
    { key: 'authToken', label: 'Auth Token', type: 'password', placeholder: 'token' },
    { key: 'fromNumber', label: 'From Number', type: 'tel', placeholder: '+34600000000' },
  ],
};
