export default function BrandEmblem({ size = 26 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 28 28" fill="none" aria-hidden="true">
      <path
        d="M7 21L19.5 6.5C21 8 21.5 11.5 18.5 15C15.5 18.5 10.5 19.5 7 21Z"
        stroke="#1C2521"
        strokeWidth="1.4"
        strokeLinejoin="round"
      />
      <path d="M7 21L14 13" stroke="#1B4332" strokeWidth="1.3" strokeLinecap="round" />
      <path d="M15 21C18.5 21 21.5 18.5 22 14.5" stroke="#4A6B58" strokeWidth="1.2" strokeLinecap="round" />
    </svg>
  );
}
