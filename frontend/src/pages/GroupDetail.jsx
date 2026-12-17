import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  Check,
  CheckCircle2,
  Copy,
  ExternalLink,
  Pencil,
  Trash2,
  UserPlus,
  Users,
  X,
} from 'lucide-react';
import Navbar from '../components/Navbar';
import api, { formatMoney, getErrorMsg } from '../api/api';

export default function GroupDetail({ user, onLogout }) {
  const { groupId } = useParams();
  const navigate = useNavigate();

  const [group, setGroup] = useState(null);
  const [simplify, setSimplify] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [copiedIdx, setCopiedIdx] = useState(null);

  // Add Expense form state
  const [description, setDescription] = useState('');
  const [totalAmount, setTotalAmount] = useState('');
  const [paidByUserId, setPaidByUserId] = useState('');
  const [splitType, setSplitType] = useState('EQUAL');
  const [selectedIds, setSelectedIds] = useState([]);
  const [customSplits, setCustomSplits] = useState({});
  const [submittingExpense, setSubmittingExpense] = useState(false);

  // Edit Expense modal state
  const [editingExpense, setEditingExpense] = useState(null);
  const [editDescription, setEditDescription] = useState('');
  const [editAmount, setEditAmount] = useState('');
  const [editPaidBy, setEditPaidBy] = useState('');
  const [editSplitType, setEditSplitType] = useState('EQUAL');
  const [editSelectedIds, setEditSelectedIds] = useState([]);
  const [editCustomSplits, setEditCustomSplits] = useState({});
  const [savingEdit, setSavingEdit] = useState(false);

  const [memberEmail, setMemberEmail] = useState('');

  const loadData = async () => {
    try {
      const [groupRes, simplifyRes] = await Promise.all([
        api.get(`/groups/${groupId}`),
        api.get(`/groups/${groupId}/simplify`),
      ]);
      setGroup(groupRes.data);
      setSimplify(simplifyRes.data);

      const members = groupRes.data.members || [];
      if (!paidByUserId && members.length > 0) {
        setPaidByUserId(String(user?.id || members[0].id));
      }
      setSelectedIds(members.map((m) => m.id));
    } catch (err) {
      setError(getErrorMsg(err, 'Could not load group details'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [groupId]);

  const toggleParticipant = (id) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const toggleEditParticipant = (id) => {
    setEditSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const handleAddExpense = async (e) => {
    e.preventDefault();
    setError('');
    setMessage('');
    setSubmittingExpense(true);

    try {
      const payload = {
        description,
        totalAmount: Number(totalAmount),
        paidByUserId: Number(paidByUserId),
        splitType,
        participantIds: splitType === 'EQUAL' ? selectedIds : null,
        customSplits:
          splitType === 'CUSTOM'
            ? group.members.map((m) => ({
                userId: m.id,
                owedAmount: Number(customSplits[m.id] || 0),
              }))
            : null,
      };

      await api.post(`/groups/${groupId}/expenses`, payload);
      setDescription('');
      setTotalAmount('');
      setCustomSplits({});
      setMessage('Expense recorded and settlement plan updated.');
      setTimeout(() => setMessage(''), 2800);
      await loadData();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not add expense'));
    } finally {
      setSubmittingExpense(false);
    }
  };

  const openEditModal = (exp) => {
    setError('');
    setEditingExpense(exp);
    setEditDescription(exp.description);
    setEditAmount(String(exp.totalAmount));
    setEditPaidBy(String(exp.paidBy.id));

    const splitUserIds = exp.splits.map((s) => s.user.id);
    const amounts = exp.splits.map((s) => Number(s.owedAmount));
    const maxDiff = amounts.length > 0 ? Math.max(...amounts) - Math.min(...amounts) : 0;
    const looksEqual = maxDiff <= 0.02;

    setEditSplitType(looksEqual ? 'EQUAL' : 'CUSTOM');
    setEditSelectedIds(splitUserIds.length > 0 ? splitUserIds : group.members.map((m) => m.id));

    const customMap = {};
    exp.splits.forEach((s) => {
      customMap[s.user.id] = String(s.owedAmount);
    });
    setEditCustomSplits(customMap);
  };

  const handleSaveEdit = async (e) => {
    e.preventDefault();
    if (!editingExpense) return;
    setError('');
    setMessage('');
    setSavingEdit(true);

    try {
      const payload = {
        description: editDescription,
        totalAmount: Number(editAmount),
        paidByUserId: Number(editPaidBy),
        splitType: editSplitType,
        participantIds: editSplitType === 'EQUAL' ? editSelectedIds : null,
        customSplits:
          editSplitType === 'CUSTOM'
            ? group.members.map((m) => ({
                userId: m.id,
                owedAmount: Number(editCustomSplits[m.id] || 0),
              }))
            : null,
      };

      await api.put(`/groups/${groupId}/expenses/${editingExpense.id}`, payload);
      setEditingExpense(null);
      setMessage('Expense updated and balances recalculated.');
      setTimeout(() => setMessage(''), 2800);
      await loadData();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not update expense'));
    } finally {
      setSavingEdit(false);
    }
  };

  const handleDeleteExpense = async (exp) => {
    const confirmed = window.confirm(`Delete "${exp.description}" (${formatMoney(exp.totalAmount)})?`);
    if (!confirmed) return;

    setError('');
    setMessage('');
    try {
      await api.delete(`/groups/${groupId}/expenses/${exp.id}`);
      setMessage(`Deleted "${exp.description}" and recalculated balances.`);
      setTimeout(() => setMessage(''), 2800);
      await loadData();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not delete expense'));
    }
  };

  const handleRemoveMemberFromExpense = async (exp, split) => {
    setError('');
    setMessage('');
    try {
      await api.delete(`/groups/${groupId}/expenses/${exp.id}/members/${split.user.id}`);
      setMessage(`Removed ${split.user.name} from "${exp.description}" and updated splits.`);
      setTimeout(() => setMessage(''), 2800);
      await loadData();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not remove member from expense'));
    }
  };

  const handleSettle = async (tx) => {
    setError('');
    setMessage('');
    try {
      const res = await api.post(`/groups/${groupId}/settle`, {
        fromUserId: tx.fromUser.id,
        toUserId: tx.toUser.id,
        amount: tx.amount,
      });
      setSimplify(res.data);
      const groupRes = await api.get(`/groups/${groupId}`);
      setGroup(groupRes.data);
      setMessage(`Settled ${formatMoney(tx.amount)} from ${tx.fromUser.name} to ${tx.toUser.name}.`);
      setTimeout(() => setMessage(''), 3000);
    } catch (err) {
      setError(getErrorMsg(err, 'Could not record settlement'));
    }
  };

  const handleAddMember = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await api.post(`/groups/${groupId}/members`, { email: memberEmail });
      setMemberEmail('');
      setMessage('Member added to group!');
      setTimeout(() => setMessage(''), 2500);
      await loadData();
    } catch (err) {
      setError(getErrorMsg(err, 'Could not add member'));
    }
  };

  const handleDeleteGroup = async () => {
    const confirmed = window.confirm(
      `Delete group "${group.name}" and all its expenses? This cannot be undone.`
    );
    if (!confirmed) return;

    setError('');
    try {
      await api.delete(`/groups/${groupId}`);
      navigate('/');
    } catch (err) {
      setError(getErrorMsg(err, 'Could not delete group'));
    }
  };

  const copyUpiLink = (link, idx) => {
    navigator.clipboard.writeText(link);
    setCopiedIdx(idx);
    setTimeout(() => setCopiedIdx(null), 1600);
  };

  if (loading) {
    return (
      <div className="paper-canvas min-h-screen text-[#1C2521]">
        <Navbar user={user} onLogout={onLogout} />
        <div className="mx-auto max-w-6xl px-6 py-12">
          <div className="paper-card rounded-xl p-12 text-center text-sm text-[#5C6660]">
            Calculating simplified transfers...
          </div>
        </div>
      </div>
    );
  }

  const parsedAmount = Number(totalAmount || 0);
  const perPerson = selectedIds.length > 0 && parsedAmount > 0 ? parsedAmount / selectedIds.length : 0;
  const customSum = (group?.members || []).reduce((sum, m) => sum + Number(customSplits[m.id] || 0), 0);
  const customRemaining = Math.round((parsedAmount - customSum) * 100) / 100;

  const parsedEditAmount = Number(editAmount || 0);
  const editPerPerson =
    editSelectedIds.length > 0 && parsedEditAmount > 0 ? parsedEditAmount / editSelectedIds.length : 0;
  const editCustomSum = (group?.members || []).reduce(
    (sum, m) => sum + Number(editCustomSplits[m.id] || 0),
    0
  );
  const editCustomRemaining = Math.round((parsedEditAmount - editCustomSum) * 100) / 100;

  const rawCount = simplify?.rawTransactionCount || 0;
  const simpleCount = simplify?.simplifiedTransactionCount || 0;
  const reductionPct = rawCount > 0 ? Math.round(((rawCount - simpleCount) / rawCount) * 100) : 0;
  const myBalance = simplify?.memberBalances?.find((b) => b.user.id === user?.id)?.netBalance || 0;
  const maxAbsBalance = Math.max(
    1,
    ...(simplify?.memberBalances || []).map((b) => Math.abs(Number(b.netBalance || 0)))
  );

  return (
    <div className="paper-canvas min-h-screen text-[#1C2521]">
      <Navbar user={user} onLogout={onLogout} />

      <main className="mx-auto max-w-6xl px-6 py-8">
        <Link
          to="/"
          className="mb-5 inline-flex items-center gap-1.5 text-xs font-medium text-[#5C6660] transition hover:text-[#1B4332]"
        >
          <ArrowLeft size={14} /> Back to all ledgers
        </Link>

        {error && (
          <div className="mb-5 rounded-lg border border-[#C86D51]/35 bg-[#C86D51]/10 px-4 py-3 text-sm text-[#9A3F25]">
            {error}
          </div>
        )}
        {message && (
          <div className="mb-5 rounded-lg border border-[#1B4332]/25 bg-[#1B4332]/10 px-4 py-3 text-sm text-[#1B4332]">
            {message}
          </div>
        )}

        {group && simplify && (
          <>
            {/* HEADER */}
            <div className="mb-8 flex flex-wrap items-end justify-between gap-4 border-b border-[#1C2521]/10 pb-6">
              <div>
                <h1 className="font-serif-editorial text-3xl font-normal tracking-[-0.02em] text-[#1C2521] sm:text-4xl">
                  {group.name}
                </h1>
                <div className="mt-1.5 flex items-center gap-2.5 text-xs text-[#5C6660]">
                  <span className="inline-flex items-center gap-1">
                    <Users size={13} /> {group.members.length} members
                  </span>
                  <span>•</span>
                  <span>Created by {group.createdBy.name}</span>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-3">
                <div className="paper-card rounded-xl px-4 py-2.5">
                  <div className="text-[11px] text-[#5C6660]">Total Spend</div>
                  <div className="font-serif-editorial text-2xl font-medium text-[#1C2521]">
                    {formatMoney(group.totalSpend)}
                  </div>
                </div>
                <div className="paper-card rounded-xl px-4 py-2.5">
                  <div className="text-[11px] text-[#5C6660]">Your Net Balance</div>
                  <div
                    className={`font-serif-editorial text-2xl font-medium ${
                      Number(myBalance) > 0
                        ? 'text-[#1B4332]'
                        : Number(myBalance) < 0
                        ? 'text-[#C86D51]'
                        : 'text-[#1C2521]'
                    }`}
                  >
                    {Number(myBalance) > 0 ? `+${formatMoney(myBalance)}` : formatMoney(myBalance)}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={handleDeleteGroup}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-[#C86D51]/30 bg-white px-3.5 py-2 text-xs font-medium text-[#B45338] transition hover:bg-[#C86D51]/10 cursor-pointer"
                >
                  <Trash2 size={14} /> Delete Group
                </button>
              </div>
            </div>

            {/* BEFORE vs AFTER DEBT SIMPLIFICATION */}
            <section className="mb-9">
              <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
                <h2 className="font-serif-editorial text-2xl font-normal text-[#1C2521]">
                  Before vs. After Simplification
                </h2>
                {rawCount > 0 && (
                  <span className="mono rounded-full border border-[#1B4332]/25 bg-[#1B4332]/10 px-3.5 py-1 text-xs font-medium text-[#1B4332]">
                    {rawCount} raw IOUs → {simpleCount} transfers ({reductionPct}% fewer payments)
                  </span>
                )}
              </div>

              <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
                {/* BEFORE CARD */}
                <div className="paper-card rounded-xl border-t-2 border-t-[#C86D51] p-5">
                  <div className="mb-4 flex items-center justify-between">
                    <div>
                      <div className="text-[11px] font-semibold tracking-wider text-[#C86D51] uppercase">
                        Before Optimization
                      </div>
                      <h3 className="font-serif-editorial text-xl font-normal text-[#1C2521]">Raw Pairwise IOUs</h3>
                    </div>
                    <span className="mono rounded-full border border-[#C86D51]/30 bg-[#C86D51]/10 px-2.5 py-0.5 text-xs font-medium text-[#B45338]">
                      {rawCount} IOUs
                    </span>
                  </div>

                  {simplify.rawTransactions.length === 0 ? (
                    <p className="py-6 text-sm text-[#848D87]">
                      No expenses yet. Record an expense to see pairwise IOUs.
                    </p>
                  ) : (
                    <div className="max-h-80 divide-y divide-dashed divide-[#1C2521]/12 overflow-y-auto pr-1">
                      {simplify.rawTransactions.map((item, i) => (
                        <div key={i} className="flex items-center justify-between gap-3 py-2.5">
                          <div className="min-w-0">
                            <div className="text-sm text-[#1C2521]">
                              <span className="font-medium">{item.fromUser.name}</span>{' '}
                              <span className="text-[#848D87]">owes</span>{' '}
                              <span className="font-medium">{item.toUser.name}</span>
                            </div>
                            <div className="truncate text-xs text-[#848D87]">{item.description}</div>
                          </div>
                          <span className="mono shrink-0 text-sm font-semibold text-[#C86D51]">
                            {formatMoney(item.amount)}
                          </span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                {/* AFTER CARD */}
                <div className="paper-card rounded-xl border-t-2 border-t-[#1B4332] p-5">
                  <div className="mb-4 flex items-center justify-between">
                    <div>
                      <div className="text-[11px] font-semibold tracking-wider text-[#1B4332] uppercase">
                        After Graph Engine
                      </div>
                      <h3 className="font-serif-editorial text-xl font-normal text-[#1C2521]">
                        Minimum UPI Transfers
                      </h3>
                    </div>
                    <span className="mono rounded-full border border-[#1B4332]/25 bg-[#1B4332]/10 px-2.5 py-0.5 text-xs font-medium text-[#1B4332]">
                      {simpleCount} transfers
                    </span>
                  </div>

                  {simplify.simplifiedTransactions.length === 0 ? (
                    <div className="py-8 text-center text-[#1B4332]">
                      <CheckCircle2 size={28} className="mx-auto mb-2" />
                      <div className="font-serif-editorial text-lg">All group balances are settled.</div>
                    </div>
                  ) : (
                    <div className="space-y-3">
                      {simplify.simplifiedTransactions.map((tx, idx) => (
                        <div
                          key={idx}
                          className="rounded-xl border border-[#1C2521]/10 bg-white p-3.5"
                        >
                          <div className="mb-3 flex items-center justify-between gap-2">
                            <div className="flex items-center gap-2 text-sm font-medium text-[#1C2521]">
                              <span>{tx.fromUser.name}</span>
                              <ArrowRight size={14} className="text-[#1B4332]" />
                              <span>{tx.toUser.name}</span>
                            </div>

                            <span className="mono text-base font-semibold text-[#1B4332]">
                              {formatMoney(tx.amount)}
                            </span>
                          </div>

                          <div className="flex flex-wrap items-center gap-2">
                            {tx.upiLink ? (
                              <>
                                <a
                                  href={tx.upiLink}
                                  className="inline-flex items-center gap-1.5 rounded-lg bg-[#1B4332] px-3 py-1.5 text-xs font-medium text-white transition hover:bg-[#143326]"
                                >
                                  <ExternalLink size={12} /> Pay via UPI
                                </a>
                                <button
                                  type="button"
                                  onClick={() => copyUpiLink(tx.upiLink, idx)}
                                  className="inline-flex items-center gap-1.5 rounded-lg border border-[#1C2521]/14 bg-[#FBF9F4] px-3 py-1.5 text-xs font-medium text-[#1C2521] transition hover:bg-[#F4EFE6] cursor-pointer"
                                >
                                  {copiedIdx === idx ? <Check size={12} className="text-[#1B4332]" /> : <Copy size={12} />}
                                  {copiedIdx === idx ? 'Copied!' : 'Copy UPI Link'}
                                </button>
                              </>
                            ) : (
                              <span className="rounded-lg border border-[#1C2521]/10 bg-[#FBF9F4] px-2.5 py-1 text-xs text-[#5C6660]">
                                Receiver has no UPI ID
                              </span>
                            )}

                            <button
                              type="button"
                              onClick={() => handleSettle(tx)}
                              className="ml-auto inline-flex items-center gap-1.5 rounded-lg border border-[#1B4332]/25 bg-[#1B4332]/10 px-3 py-1.5 text-xs font-medium text-[#1B4332] transition hover:bg-[#1B4332]/18 cursor-pointer"
                            >
                              <CheckCircle2 size={12} /> Mark Settled
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </section>

            {/* MAIN 2-COLUMN WORKSPACE */}
            <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
              {/* POCKET LEDGER */}
              <div className="paper-card rounded-xl p-6 lg:col-span-7">
                <div className="mb-4 flex items-center justify-between">
                  <h3 className="font-serif-editorial text-2xl font-normal text-[#1C2521]">Pocket Ledger</h3>
                  <span className="text-xs text-[#848D87]">{group.expenses.length} entries</span>
                </div>

                {group.expenses.length === 0 ? (
                  <p className="py-6 text-sm text-[#848D87]">No expenses recorded yet.</p>
                ) : (
                  <div className="divide-y divide-dashed divide-[#1C2521]/12">
                    {group.expenses.map((exp) => (
                      <div key={exp.id} className="py-3.5">
                        <div className="flex items-start justify-between gap-3">
                          <div>
                            <div className="flex items-center gap-2">
                              <span className="text-sm font-medium text-[#1C2521]">{exp.description}</span>
                              {exp.settlement && (
                                <span className="inline-flex items-center gap-1 rounded-full border border-[#1B4332]/25 bg-[#1B4332]/10 px-2 py-0.5 text-[11px] font-medium text-[#1B4332]">
                                  <CheckCircle2 size={10} /> Settled
                                </span>
                              )}
                            </div>
                            <div className="mt-0.5 text-xs text-[#5C6660]">
                              Paid by <span className="font-medium text-[#1C2521]">{exp.paidBy.name}</span>
                            </div>
                          </div>

                          <div className="flex items-center gap-2">
                            <span className="mono text-sm font-semibold text-[#1B4332]">
                              {formatMoney(exp.totalAmount)}
                            </span>
                            {!exp.settlement && (
                              <button
                                type="button"
                                onClick={() => openEditModal(exp)}
                                title="Edit expense"
                                className="inline-flex items-center gap-1 rounded-md border border-[#1C2521]/12 bg-white px-2 py-1 text-[11px] font-medium text-[#5C6660] transition hover:border-[#1B4332]/40 hover:text-[#1B4332] cursor-pointer"
                              >
                                <Pencil size={11} /> Edit
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => handleDeleteExpense(exp)}
                              title="Delete entry"
                              className="inline-flex items-center gap-1 rounded-md border border-[#C86D51]/25 bg-white px-2 py-1 text-[11px] font-medium text-[#B45338] transition hover:bg-[#C86D51]/10 cursor-pointer"
                            >
                              <Trash2 size={11} /> Delete
                            </button>
                          </div>
                        </div>

                        <div className="mt-2.5 flex flex-wrap gap-1.5">
                          {exp.splits.map((s) => (
                            <span
                              key={s.id}
                              className="mono inline-flex items-center gap-1.5 rounded-full border border-[#1C2521]/10 bg-white py-0.5 pl-2.5 pr-2 text-[11px] text-[#5C6660]"
                            >
                              <span>
                                {s.user.name}: {formatMoney(s.owedAmount)}
                              </span>
                              {!exp.settlement && exp.splits.length > 1 && (
                                <button
                                  type="button"
                                  onClick={() => handleRemoveMemberFromExpense(exp, s)}
                                  title={`Remove ${s.user.name} from this expense`}
                                  aria-label={`Remove ${s.user.name} from ${exp.description}`}
                                  className="grid h-4 w-4 place-items-center rounded-full text-[#848D87] transition hover:bg-[#C86D51]/15 hover:text-[#B45338] cursor-pointer"
                                >
                                  <X size={10} />
                                </button>
                              )}
                            </span>
                          ))}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* RIGHT COLUMN: RECORD EXPENSE + MEMBER BALANCES */}
              <div className="space-y-6 lg:col-span-5">
                <div className="paper-card rounded-xl p-6">
                  <h3 className="font-serif-editorial mb-4 text-2xl font-normal text-[#1C2521]">
                    Record an expense
                  </h3>

                  <form onSubmit={handleAddExpense} className="space-y-3.5">
                    <div>
                      <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Description</label>
                      <input
                        value={description}
                        onChange={(e) => setDescription(e.target.value)}
                        placeholder="Beachside Dinner"
                        required
                        className="h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none focus:border-[#1B4332]"
                      />
                    </div>

                    <div className="grid grid-cols-2 gap-3">
                      <div>
                        <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Amount (₹)</label>
                        <input
                          type="number"
                          step="0.01"
                          min="0.01"
                          value={totalAmount}
                          onChange={(e) => setTotalAmount(e.target.value)}
                          placeholder="1200.00"
                          required
                          className="mono h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] placeholder-[#848D87] outline-none focus:border-[#1B4332]"
                        />
                      </div>

                      <div>
                        <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Paid by</label>
                        <select
                          value={paidByUserId}
                          onChange={(e) => setPaidByUserId(e.target.value)}
                          className="h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-2.5 text-sm text-[#1C2521] outline-none focus:border-[#1B4332]"
                        >
                          {group.members.map((m) => (
                            <option key={m.id} value={m.id}>
                              {m.name} {m.id === user?.id ? '(You)' : ''}
                            </option>
                          ))}
                        </select>
                      </div>
                    </div>

                    <div>
                      <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Split mode</label>
                      <div className="grid grid-cols-2 rounded-lg border border-[#1C2521]/12 bg-[#F4EFE6] p-1">
                        <button
                          type="button"
                          onClick={() => setSplitType('EQUAL')}
                          className={`rounded-md py-1.5 text-xs font-medium transition cursor-pointer ${
                            splitType === 'EQUAL' ? 'bg-white text-[#1C2521] shadow-xs' : 'text-[#5C6660]'
                          }`}
                        >
                          Equal Split
                        </button>
                        <button
                          type="button"
                          onClick={() => setSplitType('CUSTOM')}
                          className={`rounded-md py-1.5 text-xs font-medium transition cursor-pointer ${
                            splitType === 'CUSTOM' ? 'bg-white text-[#1C2521] shadow-xs' : 'text-[#5C6660]'
                          }`}
                        >
                          Custom Amounts
                        </button>
                      </div>
                    </div>

                    {splitType === 'EQUAL' ? (
                      <div>
                        <div className="mb-2 flex items-center justify-between text-xs">
                          <span className="font-medium text-[#1C2521]">
                            Split among ({selectedIds.length}) <span className="font-normal text-[#848D87]">• click to toggle</span>
                          </span>
                          {perPerson > 0 && (
                            <span className="mono font-medium text-[#1B4332]">
                              ~{formatMoney(perPerson)} / person
                            </span>
                          )}
                        </div>
                        <div className="flex flex-wrap gap-1.5">
                          {group.members.map((m) => {
                            const active = selectedIds.includes(m.id);
                            return (
                              <button
                                key={m.id}
                                type="button"
                                onClick={() => toggleParticipant(m.id)}
                                title={active ? `Remove ${m.name} from split` : `Include ${m.name} in split`}
                                className={`inline-flex items-center gap-1 rounded-full border px-3 py-1 text-xs font-medium transition cursor-pointer ${
                                  active
                                    ? 'border-[#1B4332] bg-[#1B4332] text-white'
                                    : 'border-[#1C2521]/15 bg-white text-[#848D87] line-through'
                                }`}
                              >
                                <span>{m.name}</span>
                                {active && <X size={11} className="opacity-75" />}
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    ) : (
                      <div className="space-y-2">
                        <div className="flex items-center justify-between text-xs">
                          <span className="font-medium text-[#1C2521]">Custom shares</span>
                          <span
                            className={`mono font-medium ${
                              Math.abs(customRemaining) < 0.001 && parsedAmount > 0
                                ? 'text-[#1B4332]'
                                : 'text-[#C86D51]'
                            }`}
                          >
                            {Math.abs(customRemaining) < 0.001
                              ? 'Matches total'
                              : `Remaining: ${formatMoney(customRemaining)}`}
                          </span>
                        </div>
                        {group.members.map((m) => (
                          <div key={m.id} className="flex items-center justify-between gap-2">
                            <span className="text-xs font-medium text-[#1C2521]">{m.name}</span>
                            <div className="flex items-center gap-1.5">
                              <input
                                type="number"
                                step="0.01"
                                min="0"
                                placeholder="0.00"
                                value={customSplits[m.id] || ''}
                                onChange={(e) =>
                                  setCustomSplits((prev) => ({ ...prev, [m.id]: e.target.value }))
                                }
                                className="mono h-9 w-28 rounded-lg border border-[#1C2521]/15 bg-white px-2.5 text-xs text-[#1C2521] outline-none focus:border-[#1B4332]"
                              />
                              <button
                                type="button"
                                title={`Exclude ${m.name} (set to ₹0)`}
                                onClick={() => setCustomSplits((prev) => ({ ...prev, [m.id]: '0.00' }))}
                                className="grid h-7 w-7 place-items-center rounded-md border border-[#1C2521]/12 bg-white text-[#848D87] transition hover:border-[#C86D51]/40 hover:text-[#B45338] cursor-pointer"
                              >
                                <X size={12} />
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}

                    <button
                      type="submit"
                      disabled={submittingExpense}
                      className="h-10 w-full rounded-lg bg-[#1B4332] text-sm font-medium text-white transition hover:bg-[#143326] disabled:opacity-55 cursor-pointer"
                    >
                      {submittingExpense ? 'Recording...' : 'Add to Ledger'}
                    </button>
                  </form>
                </div>

                {/* MEMBER BALANCES */}
                <div className="paper-card rounded-xl p-6">
                  <h3 className="font-serif-editorial mb-4 text-2xl font-normal text-[#1C2521]">
                    Member balances
                  </h3>
                  <div className="space-y-3">
                    {simplify.memberBalances.map((mb) => {
                      const net = Number(mb.netBalance || 0);
                      const pct = Math.min(100, Math.round((Math.abs(net) / maxAbsBalance) * 100));
                      return (
                        <div key={mb.user.id} className="text-xs">
                          <div className="mb-1 flex items-center justify-between">
                            <span className="font-medium text-[#1C2521]">
                              {mb.user.name} {mb.user.id === user?.id ? '(You)' : ''}
                            </span>
                            <span
                              className={`mono font-semibold ${
                                net > 0 ? 'text-[#1B4332]' : net < 0 ? 'text-[#C86D51]' : 'text-[#5C6660]'
                              }`}
                            >
                              {net > 0 ? `+${formatMoney(net)}` : formatMoney(net)}
                            </span>
                          </div>
                          <div className="h-1.5 overflow-hidden rounded-full bg-[#EBE5D9]">
                            <div
                              className={`h-full rounded-full ${net > 0 ? 'bg-[#1B4332]' : 'bg-[#C86D51]'}`}
                              style={{ width: `${net === 0 ? 0 : Math.max(8, pct)}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>

                  <form onSubmit={handleAddMember} className="mt-5 border-t border-dashed border-[#1C2521]/12 pt-4">
                    <label className="mb-1.5 block text-xs font-medium text-[#5C6660]">
                      Add registered friend by email
                    </label>
                    <div className="flex gap-2">
                      <input
                        type="email"
                        value={memberEmail}
                        onChange={(e) => setMemberEmail(e.target.value)}
                        placeholder="friend@example.com"
                        required
                        className="h-9 flex-1 rounded-lg border border-[#1C2521]/15 bg-white px-3 text-xs text-[#1C2521] placeholder-[#848D87] outline-none focus:border-[#1B4332]"
                      />
                      <button
                        type="submit"
                        className="inline-flex items-center gap-1 rounded-lg border border-[#1C2521]/15 bg-white px-3 py-1.5 text-xs font-medium text-[#1C2521] transition hover:bg-[#F4EFE6] cursor-pointer"
                      >
                        <UserPlus size={13} /> Add
                      </button>
                    </div>
                  </form>
                </div>
              </div>
            </div>
          </>
        )}
      </main>

      {/* EDIT EXPENSE MODAL */}
      {editingExpense && group && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#1C2521]/40 px-4 backdrop-blur-xs">
          <div className="paper-card w-full max-w-md rounded-2xl p-6">
            <div className="mb-4 flex items-center justify-between">
              <h3 className="font-serif-editorial text-2xl font-normal text-[#1C2521]">Edit expense</h3>
              <button
                type="button"
                onClick={() => setEditingExpense(null)}
                className="rounded-lg p-1.5 text-[#5C6660] hover:bg-[#1C2521]/5 hover:text-[#1C2521] cursor-pointer"
              >
                <X size={18} />
              </button>
            </div>

            <form onSubmit={handleSaveEdit} className="space-y-3.5">
              <div>
                <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Description</label>
                <input
                  value={editDescription}
                  onChange={(e) => setEditDescription(e.target.value)}
                  required
                  className="h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] outline-none focus:border-[#1B4332]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Amount (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0.01"
                    value={editAmount}
                    onChange={(e) => setEditAmount(e.target.value)}
                    required
                    className="mono h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-3 text-sm text-[#1C2521] outline-none focus:border-[#1B4332]"
                  />
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Paid by</label>
                  <select
                    value={editPaidBy}
                    onChange={(e) => setEditPaidBy(e.target.value)}
                    className="h-10 w-full rounded-lg border border-[#1C2521]/15 bg-white px-2.5 text-sm text-[#1C2521] outline-none focus:border-[#1B4332]"
                  >
                    {group.members.map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.name} {m.id === user?.id ? '(You)' : ''}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="mb-1.5 block text-xs font-medium text-[#1C2521]">Split mode</label>
                <div className="grid grid-cols-2 rounded-lg border border-[#1C2521]/12 bg-[#F4EFE6] p-1">
                  <button
                    type="button"
                    onClick={() => setEditSplitType('EQUAL')}
                    className={`rounded-md py-1.5 text-xs font-medium transition cursor-pointer ${
                      editSplitType === 'EQUAL' ? 'bg-white text-[#1C2521] shadow-xs' : 'text-[#5C6660]'
                    }`}
                  >
                    Equal Split
                  </button>
                  <button
                    type="button"
                    onClick={() => setEditSplitType('CUSTOM')}
                    className={`rounded-md py-1.5 text-xs font-medium transition cursor-pointer ${
                      editSplitType === 'CUSTOM' ? 'bg-white text-[#1C2521] shadow-xs' : 'text-[#5C6660]'
                    }`}
                  >
                    Custom Amounts
                  </button>
                </div>
              </div>

              {editSplitType === 'EQUAL' ? (
                <div>
                  <div className="mb-2 flex items-center justify-between text-xs">
                    <span className="font-medium text-[#1C2521]">
                      Split among ({editSelectedIds.length}) <span className="font-normal text-[#848D87]">• click to toggle</span>
                    </span>
                    {editPerPerson > 0 && (
                      <span className="mono font-medium text-[#1B4332]">
                        ~{formatMoney(editPerPerson)} / person
                      </span>
                    )}
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {group.members.map((m) => {
                      const active = editSelectedIds.includes(m.id);
                      return (
                        <button
                          key={m.id}
                          type="button"
                          onClick={() => toggleEditParticipant(m.id)}
                          title={active ? `Remove ${m.name} from split` : `Include ${m.name} in split`}
                          className={`inline-flex items-center gap-1 rounded-full border px-3 py-1 text-xs font-medium transition cursor-pointer ${
                            active
                              ? 'border-[#1B4332] bg-[#1B4332] text-white'
                              : 'border-[#1C2521]/15 bg-white text-[#848D87] line-through'
                          }`}
                        >
                          <span>{m.name}</span>
                          {active && <X size={11} className="opacity-75" />}
                        </button>
                      );
                    })}
                  </div>
                </div>
              ) : (
                <div className="space-y-2">
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-medium text-[#1C2521]">Custom shares</span>
                    <span
                      className={`mono font-medium ${
                        Math.abs(editCustomRemaining) < 0.001 && parsedEditAmount > 0
                          ? 'text-[#1B4332]'
                          : 'text-[#C86D51]'
                      }`}
                    >
                      {Math.abs(editCustomRemaining) < 0.001
                        ? 'Matches total'
                        : `Remaining: ${formatMoney(editCustomRemaining)}`}
                    </span>
                  </div>
                  {group.members.map((m) => (
                    <div key={m.id} className="flex items-center justify-between gap-2">
                      <span className="text-xs font-medium text-[#1C2521]">{m.name}</span>
                      <div className="flex items-center gap-1.5">
                        <input
                          type="number"
                          step="0.01"
                          min="0"
                          placeholder="0.00"
                          value={editCustomSplits[m.id] || ''}
                          onChange={(e) =>
                            setEditCustomSplits((prev) => ({ ...prev, [m.id]: e.target.value }))
                          }
                          className="mono h-9 w-28 rounded-lg border border-[#1C2521]/15 bg-white px-2.5 text-xs text-[#1C2521] outline-none focus:border-[#1B4332]"
                        />
                        <button
                          type="button"
                          title={`Exclude ${m.name} (set to ₹0)`}
                          onClick={() => setEditCustomSplits((prev) => ({ ...prev, [m.id]: '0.00' }))}
                          className="grid h-7 w-7 place-items-center rounded-md border border-[#1C2521]/12 bg-white text-[#848D87] transition hover:border-[#C86D51]/40 hover:text-[#B45338] cursor-pointer"
                        >
                          <X size={12} />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}

              <div className="flex gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setEditingExpense(null)}
                  className="h-10 flex-1 rounded-lg border border-[#1C2521]/15 bg-white text-sm font-medium text-[#1C2521] transition hover:bg-[#F4EFE6] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingEdit}
                  className="h-10 flex-1 rounded-lg bg-[#1B4332] text-sm font-medium text-white transition hover:bg-[#143326] disabled:opacity-55 cursor-pointer"
                >
                  {savingEdit ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
