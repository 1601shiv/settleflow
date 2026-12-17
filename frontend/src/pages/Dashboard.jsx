import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Plus, Trash2, Users, X } from 'lucide-react';
import Navbar from '../components/Navbar';
import api, { formatMoney, getErrorMsg } from '../api/api';

export default function Dashboard({ user, onLogout }) {
  const [groups, setGroups] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [showForm, setShowForm] = useState(false);
  const [name, setName] = useState('');
  const [emails, setEmails] = useState('');
  const [creating, setCreating] = useState(false);

  const loadGroups = async () => {
    try {
      const res = await api.get('/groups');
      setGroups(res.data);
    } catch (err) {
      setError(getErrorMsg(err, 'Could not load groups'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadGroups();
  }, []);

  const handleCreateGroup = async (e) => {
    e.preventDefault();
    setError('');
    setCreating(true);
    try {
      const memberEmails = emails
        .split(',')
        .map((s) => s.trim())
        .filter((s) => s.length > 0);

      await api.post('/groups', { name, memberEmails });
      setName('');
      setEmails('');
      setShowForm(false);
      await loadGroups();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not create group'));
    } finally {
      setCreating(false);
    }
  };

  const handleDeleteGroup = async (e, group) => {
    e.preventDefault();
    e.stopPropagation();
    const confirmed = window.confirm(
      `Delete group "${group.name}" and all its expenses? This cannot be undone.`
    );
    if (!confirmed) return;

    setError('');
    try {
      await api.delete(`/groups/${group.id}`);
      await loadGroups();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not delete group'));
    }
  };

  const totalSpend = groups.reduce((acc, g) => acc + Number(g.totalSpend || 0), 0);
  const totalNet = groups.reduce((acc, g) => acc + Number(g.yourNetBalance || 0), 0);

  return (
    <div className="paper-canvas min-h-screen text-[#1C2521]">
      <Navbar user={user} onLogout={onLogout} />

      <main className="mx-auto max-w-6xl px-6 py-10">
        <div className="mb-8 flex flex-wrap items-end justify-between gap-4 border-b border-[#1C2521]/10 pb-6">
          <div>
            <h1 className="font-serif-editorial text-3xl font-normal tracking-[-0.02em] text-[#1C2521] sm:text-4xl">
              Your shared ledgers.
            </h1>
            <p className="mt-1.5 text-sm text-[#5C6660]">
              Quiet, intentional group expense tracking—with minimum UPI settlements.
            </p>
          </div>

          <button
            type="button"
            onClick={() => setShowForm(!showForm)}
            className="inline-flex items-center gap-2 rounded-lg bg-[#1B4332] px-4 py-2.5 text-sm font-medium text-white transition hover:bg-[#143326] cursor-pointer"
          >
            {showForm ? <X size={16} /> : <Plus size={16} />}
            {showForm ? 'Close' : 'New Group'}
          </button>
        </div>

        {/* KPI Strip */}
        <div className="mb-8 grid grid-cols-1 gap-4 sm:grid-cols-3">
          <div className="paper-card rounded-xl px-5 py-4">
            <div className="text-xs text-[#5C6660]">Active Groups</div>
            <div className="font-serif-editorial mt-1.5 text-3xl font-medium text-[#1C2521]">{groups.length}</div>
          </div>
          <div className="paper-card rounded-xl px-5 py-4">
            <div className="text-xs text-[#5C6660]">Total Group Spend</div>
            <div className="font-serif-editorial mt-1.5 text-3xl font-medium text-[#1C2521]">
              {formatMoney(totalSpend)}
            </div>
          </div>
          <div className="paper-card rounded-xl px-5 py-4">
            <div className="text-xs text-[#5C6660]">Your Net Position</div>
            <div
              className={`font-serif-editorial mt-1.5 text-3xl font-medium ${
                totalNet > 0 ? 'text-[#1B4332]' : totalNet < 0 ? 'text-[#C86D51]' : 'text-[#1C2521]'
              }`}
            >
              {totalNet > 0 ? `+${formatMoney(totalNet)}` : formatMoney(totalNet)}
            </div>
          </div>
        </div>

        {error && (
          <div className="mb-6 rounded-lg border border-[#C86D51]/35 bg-[#C86D51]/10 px-4 py-3 text-sm text-[#9A3F25]">
            {error}
          </div>
        )}

        {showForm && (
          <div className="paper-card mb-8 rounded-xl p-6">
            <h2 className="font-serif-editorial mb-4 text-xl font-normal text-[#1C2521]">Create a new group</h2>
            <form onSubmit={handleCreateGroup} className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div>
                <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Group name</label>
                <input
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Goa Weekend Trip"
                  required
                  className="h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none focus:border-[#1B4332]"
                />
              </div>

              <div>
                <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">
                  Member emails <span className="text-[#848D87]">(comma-separated, optional)</span>
                </label>
                <input
                  value={emails}
                  onChange={(e) => setEmails(e.target.value)}
                  placeholder="diya@example.com, kabir@example.com"
                  className="h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none focus:border-[#1B4332]"
                />
              </div>

              <div className="md:col-span-2">
                <button
                  type="submit"
                  disabled={creating}
                  className="inline-flex items-center gap-2 rounded-lg bg-[#1B4332] px-4 py-2.5 text-sm font-medium text-white transition hover:bg-[#143326] disabled:opacity-55 cursor-pointer"
                >
                  <Plus size={15} />
                  {creating ? 'Creating...' : 'Create Group'}
                </button>
              </div>
            </form>
          </div>
        )}

        {loading ? (
          <div className="paper-card rounded-xl p-12 text-center text-sm text-[#5C6660]">
            Loading your groups...
          </div>
        ) : groups.length === 0 ? (
          <div className="paper-card rounded-xl p-14 text-center">
            <h3 className="font-serif-editorial text-2xl font-normal text-[#1C2521]">No ledgers yet</h3>
            <p className="mx-auto mt-1.5 max-w-sm text-sm text-[#5C6660]">
              Create your first group for a trip, flatshare, or dinner and let SettleFlow simplify the balances.
            </p>
            <button
              type="button"
              onClick={() => setShowForm(true)}
              className="mt-5 inline-flex items-center gap-2 rounded-lg bg-[#1B4332] px-4 py-2.5 text-sm font-medium text-white transition hover:bg-[#143326] cursor-pointer"
            >
              <Plus size={15} />
              Create First Group
            </button>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
            {groups.map((group) => {
              const net = Number(group.yourNetBalance || 0);
              return (
                <Link
                  key={group.id}
                  to={`/groups/${group.id}`}
                  className="paper-card group block rounded-xl p-6 transition hover:-translate-y-0.5 hover:border-[#1B4332]/35"
                >
                  <div className="mb-4 flex items-start justify-between gap-3">
                    <div>
                      <h3 className="font-serif-editorial text-2xl font-normal text-[#1C2521] transition group-hover:text-[#1B4332]">
                        {group.name}
                      </h3>
                      <div className="mt-1 flex items-center gap-2 text-xs text-[#5C6660]">
                        <span className="inline-flex items-center gap-1">
                          <Users size={13} /> {group.members.length} members
                        </span>
                        <span>•</span>
                        <span>{group.expenseCount} expenses</span>
                      </div>
                    </div>

                    <span
                      className={`mono rounded-full border px-3 py-1 text-xs font-medium ${
                        net > 0
                          ? 'border-[#1B4332]/25 bg-[#1B4332]/10 text-[#1B4332]'
                          : net < 0
                          ? 'border-[#C86D51]/35 bg-[#C86D51]/10 text-[#B45338]'
                          : 'border-[#1C2521]/12 bg-[#F4EFE6] text-[#5C6660]'
                      }`}
                    >
                      {net > 0 ? `+${formatMoney(net)}` : net < 0 ? `-${formatMoney(Math.abs(net))}` : 'Settled'}
                    </span>
                  </div>

                  <div className="mb-5 flex flex-wrap gap-1.5">
                    {group.members.slice(0, 5).map((m) => (
                      <span
                        key={m.id}
                        className="rounded-full border border-[#1C2521]/10 bg-white px-2.5 py-0.5 text-xs text-[#5C6660]"
                      >
                        {m.name}
                      </span>
                    ))}
                    {group.members.length > 5 && (
                      <span className="rounded-full border border-[#1C2521]/10 bg-white px-2.5 py-0.5 text-xs text-[#5C6660]">
                        +{group.members.length - 5} more
                      </span>
                    )}
                  </div>

                  <div className="flex items-center justify-between border-t border-dashed border-[#1C2521]/12 pt-3.5">
                    <div>
                      <div className="text-[11px] text-[#848D87]">Total Spend</div>
                      <div className="mono text-sm font-semibold text-[#1C2521]">{formatMoney(group.totalSpend)}</div>
                    </div>
                    <div className="flex items-center gap-3">
                      <button
                        type="button"
                        onClick={(e) => handleDeleteGroup(e, group)}
                        title={`Delete ${group.name}`}
                        className="inline-flex items-center gap-1 rounded-md border border-[#C86D51]/25 bg-white px-2.5 py-1 text-xs font-medium text-[#B45338] transition hover:bg-[#C86D51]/10 cursor-pointer"
                      >
                        <Trash2 size={12} /> Delete
                      </button>
                      <span className="inline-flex items-center gap-1.5 text-xs font-medium text-[#1B4332]">
                        Open Ledger <ArrowRight size={14} />
                      </span>
                    </div>
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </main>
    </div>
  );
}
