import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Eye, EyeOff } from 'lucide-react';
import BrandEmblem from '../components/BrandEmblem';
import api, { getErrorMsg } from '../api/api';

export default function Register({ onLoginSuccess }) {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [upiId, setUpiId] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const res = await api.post('/auth/register', { name, email, password, upiId });
      localStorage.setItem('token', res.data.token);
      localStorage.setItem('user', JSON.stringify(res.data.user));
      onLoginSuccess(res.data.user);
      navigate('/');
    } catch (err) {
      setError(getErrorMsg(err, 'Registration failed'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <main className="paper-canvas flex min-h-screen items-center justify-center px-6 py-10">
      <div className="paper-card w-full max-w-[430px] rounded-[14px] px-7 py-8 sm:px-9">
        <div className="mb-5 text-center">
          <div className="mb-3 inline-flex items-center gap-2">
            <BrandEmblem size={23} />
            <span className="font-serif-editorial text-xl font-medium text-[#1C2521]">SettleFlow</span>
          </div>
          <h1 className="font-serif-editorial text-[1.9rem] leading-tight font-normal tracking-[-0.015em] text-[#1C2521]">
            Create an account
          </h1>
          <p className="mt-1.5 text-[13px] text-[#5C6660]">
            Start organizing group expenses with clarity
          </p>
        </div>

        {error && (
          <div className="mb-4 rounded-lg border border-[#C86D51]/35 bg-[#C86D51]/10 px-3.5 py-2.5 text-xs font-medium text-[#9A3F25]">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-3.5">
          <div>
            <label htmlFor="reg-name" className="mb-1.5 block text-xs font-medium text-[#1C2521]">
              Full name
            </label>
            <input
              id="reg-name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Aarav Sharma"
              required
              className="h-11 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none transition focus:border-[#1B4332] focus:ring-3 focus:ring-[#1B4332]/12"
            />
          </div>

          <div>
            <label htmlFor="reg-email" className="mb-1.5 block text-xs font-medium text-[#1C2521]">
              Email address
            </label>
            <input
              id="reg-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              required
              className="h-11 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none transition focus:border-[#1B4332] focus:ring-3 focus:ring-[#1B4332]/12"
            />
          </div>

          <div>
            <label htmlFor="reg-password" className="mb-1.5 block text-xs font-medium text-[#1C2521]">
              Password
            </label>
            <div className="relative">
              <input
                id="reg-password"
                type={showPassword ? 'text' : 'password'}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Minimum 6 characters"
                minLength={6}
                required
                className="h-11 w-full rounded-lg border border-[#1C2521]/15 bg-white pl-3 pr-10 text-sm text-[#1C2521] placeholder-[#848D87] outline-none transition focus:border-[#1B4332] focus:ring-3 focus:ring-[#1B4332]/12"
              />
              <button
                type="button"
                onClick={() => setShowPassword(!showPassword)}
                aria-label="Toggle password visibility"
                className="absolute right-2 top-1/2 grid h-8 w-8 -translate-y-1/2 place-items-center rounded-md text-[#848D87] transition hover:bg-[#1C2521]/5 hover:text-[#1C2521] cursor-pointer"
              >
                {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
          </div>

          <div>
            <label htmlFor="reg-upi" className="mb-1.5 block text-xs font-medium text-[#1C2521]">
              UPI ID <span className="text-[#848D87]">(optional)</span>
            </label>
            <input
              id="reg-upi"
              value={upiId}
              onChange={(e) => setUpiId(e.target.value)}
              placeholder="aarav@okicici"
              className="h-11 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none transition focus:border-[#1B4332] focus:ring-3 focus:ring-[#1B4332]/12"
            />
          </div>

          <button
            type="submit"
            disabled={loading}
            className="mt-1 h-11 w-full rounded-lg bg-[#1B4332] text-sm font-medium text-white transition hover:bg-[#143326] disabled:opacity-55 cursor-pointer"
          >
            {loading ? 'Creating account...' : 'Create Account'}
          </button>
        </form>

        <p className="mt-5 text-center text-[13px] text-[#5C6660]">
          Already have an account?{' '}
          <Link to="/login" className="font-medium text-[#1B4332] hover:underline">
            Sign in
          </Link>
        </p>

        <footer className="mt-4 border-t border-[#1C2521]/8 pt-4 text-center text-[11px] text-[#848D87]">
          Secure, private, and ad-free
        </footer>
      </div>
    </main>
  );
}
