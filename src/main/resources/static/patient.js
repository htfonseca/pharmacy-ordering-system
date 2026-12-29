// What the patient sees for each status: the current step (0 to 3), a headline and a short explanation.
const STATUSES = {
  RECEIVED: [0, 'We have your prescription', 'We are checking that your medicines are in stock.'],
  STOCK_RESERVED: [0, 'Your medicines are in stock', 'We have set them aside for you. A pharmacist is next.'],
  AWAITING_APPROVAL: [1, 'Waiting for the pharmacist', 'A pharmacist will check your prescription. You can stay seated.'],
  APPROVED: [2, 'Approved by the pharmacist', 'Your medicines will be packed next.'],
  PACKAGING: [2, 'Your medicines are being packed', 'It will not be long now. You can stay seated.'],
  PACKED: [2, 'Your medicines are packed', 'We will call your number in a moment.'],
  AT_COUNTER: [2, 'Your medicines are packed', 'We will call your number in a moment.'],
  CALLED: [3, 'It’s your turn!', 'Please come to the counter to collect your medicines.'],
  COLLECTED: [4, 'All done', 'You have your medicines. Get well soon!'],
  OUT_OF_STOCK: [null, 'We cannot fill this prescription', 'Please come to the counter and we will help you find another way.'],
  REJECTED: [null, 'The pharmacist needs to talk to you', 'Please come to the counter.'],
};
const FINAL = ['COLLECTED', 'OUT_OF_STOCK', 'REJECTED'];

const $ = id => document.getElementById(id);
let updates;

// The id is in the address and in local storage, so a reload or a closed tab does not lose the number.
const currentId = () => location.hash.slice(1) || localStorage.getItem('prescription');

function start() {
  const id = currentId();
  if (id) track(id);
  else showForm();
}

// Form

async function showForm(error = '') {
  localStorage.removeItem('prescription');
  history.replaceState(null, '', location.pathname);
  $('tracking').hidden = true;
  $('submit-form').hidden = false;
  $('form-error').textContent = error;
  document.title = 'Pharmacy';
  try {
    const response = await fetch('/api/medications');
    if (!response.ok) throw new Error();
    $('medications').replaceChildren(...(await response.json()).map(medicationRow));
  } catch {
    $('form-error').textContent = 'We cannot load the medicines right now. Trying again…';
    setTimeout(() => showForm(error), 3000);
  }
}

function medicationRow({ id, name, category }) {
  const row = document.createElement('div');
  row.className = 'medication';
  row.innerHTML = `
    <label><input type="checkbox"><span></span> <small></small></label>
    <select hidden>${[1, 2, 3, 4, 5].map(n => `<option value="${n}">${n} ${n === 1 ? 'pack' : 'packs'}</option>`).join('')}</select>`;
  row.dataset.id = id;
  row.querySelector('span').textContent = name;
  row.querySelector('small').textContent = category;
  row.querySelector('select').ariaLabel = `Packs of ${name}`;
  row.querySelector('input').onchange = e => row.querySelector('select').hidden = !e.target.checked;
  return row;
}

$('submit-form').onsubmit = async event => {
  event.preventDefault();
  const items = [...document.querySelectorAll('.medication')]
    .filter(row => row.querySelector('input').checked)
    .map(row => ({ medicationId: +row.dataset.id, quantity: +row.querySelector('select').value }));
  if (!items.length) {
    $('form-error').textContent = 'Please choose at least one medicine.';
    return;
  }

  $('form-error').textContent = '';
  $('submit-button').disabled = true;
  try {
    const response = await fetch('/api/prescriptions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ patientName: $('patient-name').value, prescribedBy: $('prescribed-by').value, items }),
    });
    if (!response.ok) throw new Error();
    const prescription = await response.json();
    show(prescription);
    track(prescription.id);
  } catch {
    $('form-error').textContent =
      'We could not send your prescription. Please try again, or hand it in at the counter.';
  } finally {
    $('submit-button').disabled = false;
  }
};

// Tracking

function track(id) {
  localStorage.setItem('prescription', id);
  history.replaceState(null, '', '#' + id);
  updates?.close();
  updates = new EventSource(`/api/prescriptions/${id}/updates`);
  updates.onmessage = event => {
    $('connection').hidden = true;
    show(JSON.parse(event.data));
  };
  updates.onerror = async () => {
    showOffline();
    // The browser reconnects by itself, except when the server answered with an error.
    if (updates.readyState !== EventSource.CLOSED) return;
    const response = await fetch(`/api/prescriptions/${id}`).catch(() => null);
    if (response?.status === 404 || response?.status === 400) showForm('We could not find that prescription.');
    else setTimeout(() => track(id), 3000);
  };
}

function showOffline() {
  $('submit-form').hidden = true;
  $('tracking').hidden = false;
  $('connection').hidden = false;
}

function show(prescription) {
  const { status, ticket, note, items, needsAttention } = prescription;
  let [step, headline, message] = STATUSES[status];
  if (needsAttention) {
    headline = 'This is taking longer than usual';
    message = 'Your prescription is safe and our staff have been told. You can stay seated.';
  }

  $('submit-form').hidden = true;
  $('tracking').hidden = false;
  $('tracking').className = status === 'CALLED' ? 'ready' : step === null ? 'problem' : '';
  $('ticket').textContent = ticket;
  $('headline').textContent = headline;
  $('message').textContent = note ? `${note}. ${message}` : message;
  [...$('steps').children].forEach((li, i) => {
    li.className = i < step ? 'done' : i === step ? 'current' : '';
    li.ariaCurrent = i === step ? 'step' : null;
  });
  $('items').replaceChildren(...items.map(({ name, quantity }) => {
    const li = document.createElement('li');
    li.textContent = `${name}, ${quantity} ${quantity === 1 ? 'pack' : 'packs'}`;
    return li;
  }));

  const titleBefore = document.title;
  document.title = `${ticket}: ${headline}`;
  if (status === 'CALLED' && titleBefore !== document.title) navigator.vibrate?.([300, 150, 300]);

  $('new-prescription').hidden = !FINAL.includes(status);
  if (FINAL.includes(status)) updates?.close();
}

$('new-prescription').onclick = () => showForm();

start();
