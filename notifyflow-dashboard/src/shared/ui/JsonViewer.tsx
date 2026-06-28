import { useState } from 'react';

interface Props {
  data: Record<string, unknown>;
  initiallyExpanded?: boolean;
}

export function JsonViewer({ data, initiallyExpanded = false }: Props) {
  const [expanded, setExpanded] = useState(initiallyExpanded);

  return (
    <div className="relative">
      {!expanded && (
        <button className="text-primary-600 text-xs hover:underline" onClick={() => setExpanded(true)}>
          View payload
        </button>
      )}
      {expanded && (
        <div className="relative">
          <pre className="bg-gray-900 text-green-400 p-3 rounded-lg text-xs overflow-x-auto max-h-64">
            {JSON.stringify(data, null, 2)}
          </pre>
          <button
            className="absolute top-1 right-1 text-gray-400 hover:text-white text-xs bg-gray-700 px-2 py-0.5 rounded"
            onClick={() => setExpanded(false)}
          >
            ✕
          </button>
        </div>
      )}
    </div>
  );
}
