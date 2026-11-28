import { useEffect, useState } from 'react';
import { ExternalLink, Receipt, Send, Sparkles } from 'lucide-react';

export function ContractMode({ application, proposal, configuration, working, onCreate, onUpdate, onCreateInvoice, onSend }) {
  const [open, setOpen] = useState(Boolean(proposal));
  const [amount, setAmount] = useState('1000.00');
  const [currency, setCurrency] = useState('USD');
  const [recipientEmail, setRecipientEmail] = useState('');
  const [draft, setDraft] = useState(() => editable(proposal));
  const [dirty, setDirty] = useState(false);

  useEffect(() => { setDraft(editable(proposal)); setDirty(false); if (proposal) setOpen(true); }, [proposal]);
  if (!configuration?.enabled) return null;

  if (!open && !proposal) {
    return <button className="contract-entry" disabled={working} onClick={() => setOpen(true)}><Sparkles size={15}/> Turn this into contract work</button>;
  }

  if (!proposal) {
    return <section className="contract-mode-panel" aria-label={`Contract Mode for ${application.title}`}>
      <div className="contract-mode-heading"><div><span className="contract-kicker"><Sparkles size={14}/> Contract Mode</span><h4>Build a proposal from this opportunity</h4></div><button className="text-button" onClick={() => setOpen(false)}>Cancel</button></div>
      <p className="muted">For freelance or contract work only. You set the price; AI structures evidence-backed deliverables without sending or charging anything.</p>
      <div className="contract-create-grid"><label>Total project value<input type="number" min="10" step="0.01" value={amount} onChange={event => setAmount(event.target.value)}/></label><label>Currency<select value={currency} onChange={event => setCurrency(event.target.value)}><option>USD</option><option>SGD</option><option>EUR</option><option>GBP</option><option>AUD</option><option>CAD</option></select></label><button className="button primary" disabled={working || !configuration.aiConfigured || !amount} onClick={() => onCreate(amount, currency)}><Sparkles size={15}/> Generate draft</button></div>
      {!configuration.aiConfigured && <p className="contract-notice">AI proposal generation is not configured yet.</p>}
    </section>;
  }

  const isDraft = proposal.status === 'DRAFT';
  const invoiceCreated = proposal.status === 'INVOICE_CREATED';
  const reviewSaved = Boolean(proposal.reviewedAt) && !dirty;
  return <section className="contract-mode-panel" aria-label={`Contract proposal for ${application.title}`}>
    <div className="contract-mode-heading"><div><span className="contract-kicker"><Sparkles size={14}/> AI-assisted proposal</span><h4>{proposal.title}</h4></div><span className={`contract-status ${proposal.status.toLowerCase()}`}>{proposal.status.replaceAll('_', ' ')}</span></div>
      <p className="contract-review-note">Review required · You control the wording, price and PayPal action.</p>
    {isDraft ? <div className="proposal-editor"><label>Proposal title<input value={draft.title} onChange={event => { setDraft({ ...draft, title: event.target.value }); setDirty(true); }}/></label><label>Summary<textarea rows="3" value={draft.summary} onChange={event => { setDraft({ ...draft, summary: event.target.value }); setDirty(true); }}/></label><div className="proposal-items">{draft.items.map((item, index) => <div className="proposal-item" key={item.id || index}><div className="proposal-item-row"><label>Deliverable {index + 1}<input value={item.title} onChange={event => { setDraft(withItem(draft, index, 'title', event.target.value)); setDirty(true); }}/></label><label className="proposal-amount">{proposal.currencyCode}<input type="number" min="0.01" step="0.01" value={item.amount} onChange={event => { setDraft(withItem(draft, index, 'amount', event.target.value)); setDirty(true); }}/></label></div><label>Description<textarea rows="2" value={item.description} onChange={event => { setDraft(withItem(draft, index, 'description', event.target.value)); setDirty(true); }}/></label><p className="proposal-evidence"><strong>Evidence:</strong> {item.evidence}</p></div>)}</div><div className="contract-actions"><button className="button secondary" disabled={working} onClick={async () => { const saved = await onUpdate(reviewPayload(draft)); if (saved !== false) setDirty(false); }}>{working ? 'Saving…' : 'Save and confirm review'}</button></div></div> : <div className="proposal-readonly"><p>{proposal.summary}</p>{proposal.items.map(item => <div className="proposal-line" key={item.id}><span>{item.title}</span><strong>{proposal.currencyCode} {money(item.amount)}</strong></div>)}</div>}
    <div className="contract-total"><span>Total</span><strong>{proposal.currencyCode} {money(proposal.totalAmount)}</strong></div>
    {isDraft && <div className="paypal-step"><div><span className="contract-kicker"><Receipt size={14}/> PayPal sandbox</span><p>Create a draft invoice only after saving your review. Creating it does not send it.</p></div><label>Client sandbox email<input type="email" placeholder="buyer@example.com" value={recipientEmail} onChange={event => setRecipientEmail(event.target.value)}/></label><button className="button primary" disabled={working || !configuration.paypalConfigured || !recipientEmail || !reviewSaved} onClick={() => onCreateInvoice(recipientEmail)}><Receipt size={15}/> Create PayPal invoice</button>{!reviewSaved && <p className="contract-notice">Save and confirm the reviewed proposal before creating an invoice.</p>}{!configuration.paypalConfigured && <p className="contract-notice">PayPal sandbox credentials are not configured yet.</p>}</div>}
    {invoiceCreated && <div className="paypal-step"><div><span className="contract-kicker"><Receipt size={14}/> Invoice created</span><p>PayPal ID {proposal.paypalInvoiceId}. Sending will email the sandbox recipient.</p></div><button className="button primary" disabled={working} onClick={onSend}><Send size={15}/> Send sandbox invoice</button></div>}
    {proposal.status === 'SENT' && <div className="paypal-step"><div><span className="contract-kicker"><Send size={14}/> Sent through PayPal</span><p>The payment status will update from verified PayPal webhooks.</p></div>{proposal.payerViewUrl && <a className="button secondary" href={proposal.payerViewUrl} target="_blank" rel="noreferrer">Open invoice <ExternalLink size={14}/></a>}</div>}
    {proposal.status === 'PAID' && <p className="contract-success">Paid · PayPal confirmed this invoice through a verified webhook.</p>}
  </section>;
}

function editable(proposal) { return proposal ? { title: proposal.title, summary: proposal.summary, items: proposal.items.map(item => ({ ...item, amount: money(item.amount) })) } : { title: '', summary: '', items: [] }; }
function withItem(draft, index, field, value) { return { ...draft, items: draft.items.map((item, itemIndex) => itemIndex === index ? { ...item, [field]: value } : item) }; }
function reviewPayload(draft) { return { title: draft.title, summary: draft.summary, items: draft.items.map(({ id, title, description, amount }) => ({ id, title, description, amount })) }; }
function money(value) { return Number(value || 0).toFixed(2); }
