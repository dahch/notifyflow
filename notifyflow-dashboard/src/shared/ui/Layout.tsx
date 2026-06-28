import { Link, Outlet, useLocation } from 'react-router-dom';
import { useAuthStore } from '@shared/store/authStore';
import { useState } from 'react';
import { LayoutDashboard, GitBranch, Radio, Download, ScrollText, Sun, Moon, Menu, LogOut } from 'lucide-react';

const NAV_ITEMS = [
  { path: '/', label: 'Dashboard', Icon: LayoutDashboard },
  { path: '/rules', label: 'Rules', Icon: GitBranch },
  { path: '/channels', label: 'Channels', Icon: Radio },
  { path: '/inbound-sources', label: 'Inbound', Icon: Download },
  { path: '/logs', label: 'Logs', Icon: ScrollText },
];

export function Layout() {
  const location = useLocation();
  const { apiKey, setApiKey, clearApiKey } = useAuthStore();
  const [keyInput, setKeyInput] = useState('');
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const [dark, setDark] = useState(() => {
    if (typeof window !== 'undefined') {
      const stored = localStorage.getItem('notifyflow_theme');
      if (stored === 'dark') return true;
      if (stored === 'light') return false;
      return window.matchMedia('(prefers-color-scheme: dark)').matches;
    }
    return false;
  });

  const toggleDark = () => {
    const next = !dark;
    setDark(next);
    localStorage.setItem('notifyflow_theme', next ? 'dark' : 'light');
    document.documentElement.classList.toggle('dark', next);
  };

  if (!apiKey) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gray-50 dark:bg-surface-dark p-4">
        <div className="card max-w-md w-full text-center animate-in">
          <div className="w-12 h-12 bg-brand-500 rounded-2xl flex items-center justify-center text-white text-xl font-bold mx-auto mb-4 shadow-glow">
            NF
          </div>
          <h1 className="text-2xl font-bold text-gray-900 dark:text-white mb-1">NotifyFlow</h1>
          <p className="text-gray-400 dark:text-gray-500 text-sm mb-6">Enter your tenant API key</p>
          <input
            type="password"
            value={keyInput}
            onChange={(e) => setKeyInput(e.target.value)}
            placeholder="X-Api-Key"
            className="input-field mb-3"
            onKeyDown={(e) => e.key === 'Enter' && keyInput.trim() && setApiKey(keyInput.trim())}
          />
          <button
            className="btn-primary w-full"
            onClick={() => keyInput.trim() && setApiKey(keyInput.trim())}
            disabled={!keyInput.trim()}
          >
            Connect
          </button>
        </div>
      </div>
    );
  }

  const closeSidebar = () => setSidebarOpen(false);

  return (
    <div className="min-h-screen flex flex-col lg:flex-row bg-gray-50 dark:bg-surface-dark">
      {/* Mobile overlay */}
      {sidebarOpen && (
        <div className="fixed inset-0 bg-black/40 z-40 lg:hidden" onClick={closeSidebar} />
      )}

      {/* Sidebar */}
      <aside className={`
        fixed lg:sticky top-0 left-0 z-50 h-full w-64
        bg-white/80 dark:bg-panel-dark/90 backdrop-blur-xl
        border-r border-gray-100 dark:border-gray-800
        flex flex-col transition-transform duration-300
        ${sidebarOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'}
      `}>
        <div className="p-5 border-b border-gray-100 dark:border-gray-800 flex items-center justify-between">
          <div>
            <div className="flex items-center gap-2">
              <div className="w-8 h-8 bg-brand-500 rounded-lg flex items-center justify-center text-white text-sm font-bold">NF</div>
              <span className="text-lg font-bold text-gray-900 dark:text-white">NotifyFlow</span>
            </div>
            <p className="text-[10px] text-gray-400 dark:text-gray-500 mt-0.5 tracking-widest uppercase">Event Engine</p>
          </div>
          <button onClick={toggleDark} className="p-1.5 rounded-lg hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors" title="Toggle theme">
            {dark ? <Sun size={18} /> : <Moon size={18} />}
          </button>
        </div>

        <nav className="flex-1 p-3 space-y-1 overflow-y-auto">
          {NAV_ITEMS.map(({ path, label, Icon }) => {
            const active = location.pathname === path;
            return (
              <Link
                key={path}
                to={path}
                onClick={closeSidebar}
                className={`flex items-center gap-3 px-3 py-2.5 rounded-xl text-sm font-medium transition-all duration-200 ${
                  active
                    ? 'bg-brand-50 dark:bg-brand-500/10 text-brand-700 dark:text-brand-300 shadow-glow-sm'
                    : 'text-gray-500 dark:text-gray-400 hover:bg-gray-50 dark:hover:bg-gray-800/50 hover:text-gray-800 dark:hover:text-gray-200'
                }`}
              >
                <Icon size={18} />
                {label}
              </Link>
            );
          })}
        </nav>

        <div className="p-4 border-t border-gray-100 dark:border-gray-800">
          <button onClick={clearApiKey} className="text-xs text-gray-400 hover:text-red-400 transition-colors w-full text-left flex items-center gap-1.5">
            <LogOut size={14} /> Disconnect
          </button>
        </div>
      </aside>

      {/* Mobile header */}
      <div className="lg:hidden flex items-center justify-between p-4 bg-white/80 dark:bg-panel-dark/90 backdrop-blur-xl border-b border-gray-100 dark:border-gray-800">
        <button onClick={() => setSidebarOpen(true)} className="p-1.5 rounded-lg hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors">
          <Menu size={22} className="text-gray-600 dark:text-gray-300" />
        </button>
        <div className="flex items-center gap-2">
          <div className="w-7 h-7 bg-brand-500 rounded-lg flex items-center justify-center text-white text-xs font-bold">NF</div>
          <span className="font-bold text-gray-900 dark:text-white text-sm">NotifyFlow</span>
        </div>
        <button onClick={toggleDark} className="p-1.5 rounded-lg hover:bg-gray-100 dark:hover:bg-gray-800 transition-colors">
          {dark ? <Sun size={18} /> : <Moon size={18} />}
        </button>
      </div>

      {/* Main content */}
      <main className="flex-1 p-4 md:p-6 lg:p-8 overflow-auto animate-in">
        <Outlet />
      </main>
    </div>
  );
}
