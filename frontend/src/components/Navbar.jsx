import { Link, useNavigate } from 'react-router-dom';
import { LogOut } from 'lucide-react';
import BrandEmblem from './BrandEmblem';

export default function Navbar({ user, onLogout }) {
  const navigate = useNavigate();

  const handleLogout = () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    onLogout();
    navigate('/login');
  };

  const initials = (user?.name || 'U')
    .split(' ')
    .map((p) => p[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  return (
    <header className="sticky top-0 z-30 border-b border-[#1C2521]/10 bg-[#FBF9F4]/90 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-6">
        <Link to="/" className="flex items-center gap-2.5 text-[#1C2521] transition hover:opacity-80">
          <BrandEmblem size={26} />
          <div className="leading-tight">
            <div className="font-serif-editorial text-xl font-medium tracking-tight">SettleFlow</div>
            <div className="text-[11px] text-[#5C6660]">A Mindful Expense Simplifier</div>
          </div>
        </Link>

        {user && (
          <div className="flex items-center gap-3">
            <div className="flex items-center gap-2.5 rounded-full border border-[#1C2521]/12 bg-[#FCFBF8] py-1 pl-1.5 pr-3.5 shadow-xs">
              <span className="grid h-7 w-7 place-items-center rounded-full bg-[#1B4332] text-xs font-semibold text-white">
                {initials}
              </span>
              <div className="leading-tight">
                <div className="text-xs font-semibold text-[#1C2521]">{user.name}</div>
                {user.upiId && <div className="mono text-[11px] text-[#5C6660]">{user.upiId}</div>}
              </div>
            </div>

            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[#1C2521]/14 bg-white px-3 py-1.5 text-xs font-medium text-[#1C2521] transition hover:bg-[#F4EFE6] cursor-pointer"
            >
              <LogOut size={13} />
              Sign out
            </button>
          </div>
        )}
      </div>
    </header>
  );
}
