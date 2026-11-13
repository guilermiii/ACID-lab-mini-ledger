/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        canvas: {
          900: '#0b0f19',
          950: '#060911',
          card: '#111827',
          border: '#1f293d',
        }
      }
    },
  },
  plugins: [],
}
