export type InboundPlatform = 'stripe' | 'github' | 'jira' | 'generic_hmac' | 'generic_bearer';

export interface InboundSource {
  id: string;
  name: string;
  platform: InboundPlatform;
  config: Record<string, string>;
  active: boolean;
}

export interface InboundSourceFormData {
  name: string;
  platform: InboundPlatform;
  config: Record<string, string>;
}

export const INBOUND_PLATFORMS: InboundPlatform[] = ['stripe', 'github', 'jira', 'generic_hmac', 'generic_bearer'];

export const PLATFORM_FIELDS: Record<InboundPlatform, Array<{ key: string; label: string; type: string; placeholder: string }>> = {
  stripe: [
    { key: 'webhookSecret', label: 'Webhook Secret', type: 'password', placeholder: 'whsec_xxx' },
  ],
  github: [
    { key: 'webhookSecret', label: 'Webhook Secret', type: 'password', placeholder: 'ghwebhook_xxx' },
  ],
  jira: [
    { key: 'username', label: 'Username', type: 'text', placeholder: 'user@acme.com' },
    { key: 'apiToken', label: 'API Token', type: 'password', placeholder: 'token' },
  ],
  generic_hmac: [
    { key: 'signatureHeader', label: 'Signature Header', type: 'text', placeholder: 'X-My-Signature' },
    { key: 'secret', label: 'Shared Secret', type: 'password', placeholder: 'shared-secret' },
    { key: 'algorithm', label: 'Algorithm', type: 'text', placeholder: 'SHA256' },
  ],
  generic_bearer: [
    { key: 'tokenHeader', label: 'Token Header', type: 'text', placeholder: 'Authorization' },
    { key: 'token', label: 'Token', type: 'password', placeholder: 'Bearer xxx' },
  ],
};
