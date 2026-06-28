/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        brand: { 50: '#eef2ff', 100: '#e0e7ff', 500: '#6366f1', 600: '#4f46e5', 700: '#4338ca' },
        surface: { light: '#ffffff', dark: '#0f172a' },
        panel: { light: '#f8fafc', dark: '#1e293b' },
      },
      boxShadow: {
        'glow': '0 0 20px -5px rgba(99, 102, 241, 0.4)',
        'glow-sm': '0 0 8px -2px rgba(99, 102, 241, 0.3)',
      },
    },
  },
  plugins: [],
};
