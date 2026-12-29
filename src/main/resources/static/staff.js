const LABELS = {
  approve: 'Approve', reject: 'Reject', pack: 'Packed',
  call: 'Call number', collect: 'Handed over', retry: 'Retry',
};
const error = document.getElementById('error');

async function refresh() {
  const response = await fetch('/api/staff/prescriptions').catch(() => null);
  if (!response?.ok) {
    error.textContent = 'Cannot reach the server. This list may be out of date.';
    return;
  }
  error.textContent = '';
  const prescriptions = await response.json();
  for (const table of document.querySelectorAll('table')) {
    const statuses = table.dataset.status?.split(' ');
    const rows = prescriptions.filter(p =>
      p.needsAttention ? 'attention' in table.dataset : statuses?.includes(p.status));
    table.replaceChildren(...(rows.length ? rows.map(p => row(p, table)) : [cells('Nothing here')]));
  }
}

function row(p, table) {
  const tr = cells(
    p.ticket,
    p.patientName,
    p.items.map(i => `${i.quantity} × ${i.name}`).join(', '),
    p.prescribedBy,
    `${p.status} since ${new Date(p.updatedAt).toLocaleTimeString()}`,
  );
  const td = tr.insertCell();
  for (const action of table.dataset.actions?.split(' ') ?? []) {
    const button = document.createElement('button');
    button.textContent = LABELS[action];
    button.onclick = () => run(p, action);
    td.append(button);
  }
  return tr;
}

function cells(...texts) {
  const tr = document.createElement('tr');
  texts.forEach(text => tr.insertCell().textContent = text);
  return tr;
}

async function run(p, action) {
  const options = { method: 'POST' };
  if (action === 'reject') {
    const reason = prompt(`Why is ${p.ticket} rejected? The patient will read this.`);
    if (!reason?.trim()) return;
    options.headers = { 'Content-Type': 'application/json' };
    options.body = JSON.stringify({ reason });
  }
  const response = await fetch(`/api/staff/prescriptions/${p.id}/${action}`, options).catch(() => null);
  await refresh();
  if (!response?.ok) {
    alert((await response?.json().catch(() => null))?.detail ?? 'That did not work. Please try again.');
  }
}

refresh();
setInterval(refresh, 2000);
