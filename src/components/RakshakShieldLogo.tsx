import React from 'react';

interface RakshakShieldLogoProps {
  size?: number;
  status?: 'unverified' | 'clean' | 'warning';
}

export const RakshakShieldLogo: React.FC<RakshakShieldLogoProps> = ({
  size = 40,
  status = 'unverified',
}) => {
  const accentColor =
    status === 'clean' ? '#10B981' : status === 'warning' ? '#F59E0B' : '#2563EB';

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-label="Rakshak Shield Emblem"
      className="shrink-0"
    >
      <path
        d="M32 4L8 14V30C8 45.6 18.2 56.8 32 60C45.8 56.8 56 45.6 56 30V14L32 4Z"
        fill="#0B162C"
        stroke={accentColor}
        strokeWidth="2.5"
        strokeLinejoin="round"
      />
      <path
        d="M32 10L14 17.5V29.5C14 41.8 21.6 50.8 32 53.6C42.4 50.8 50 41.8 50 29.5V17.5L32 10Z"
        fill="#112244"
        stroke="rgba(255,255,255,0.14)"
        strokeWidth="1.2"
      />
      <path
        d="M24 32.5L29.5 38L41 25.5"
        stroke={status === 'warning' ? '#F59E0B' : '#10B981'}
        strokeWidth="3.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
};
