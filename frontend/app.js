const form = document.querySelector('#extractForm');
const urlInput = document.querySelector('#videoUrl');
const playButton = document.querySelector('#playButton');
const player = document.querySelector('#videoPlayer');
const emptyPlayer = document.querySelector('#emptyPlayer');
const loading = document.querySelector('#playerLoading');
const details = document.querySelector('#videoDetails');
const qualitySelect = document.querySelector('#qualitySelect');
const noticeText = document.querySelector('#noticeText');
const connectionText = document.querySelector('#connectionText');

let currentStreams = [];

function setNotice(message) { noticeText.textContent = message; }
function formatDuration(total) {
  const seconds = Math.max(0, Number(total) || 0);
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = Math.floor(seconds % 60);
  return h ? `${h}:${String(m).padStart(2,'0')}:${String(s).padStart(2,'0')}`
    : `${m}:${String(s).padStart(2,'0')}`;
}
function showLoading(active) {
  loading.classList.toggle('hidden', !active);
  playButton.disabled = active;
  playButton.innerHTML = active ? '<span>…</span> Getting video' : '<span>▶</span> Play video';
}
async function checkHealth() {
  try {
    const response = await fetch('/api/health', { cache: 'no-store' });
    if (!response.ok) throw new Error('Local helper did not respond.');
    connectionText.textContent = 'Local helper connected';
  } catch {
    connectionText.textContent = 'Local helper is offline';
    setNotice('Start the HuggleTube Java helper, then refresh this page.');
  }
}
function playStream(index) {
  const stream = currentStreams[index];
  if (!stream) return;
  player.src = stream.url;
  player.classList.add('visible');
  emptyPlayer.classList.add('hidden');
  player.load();
  player.play().catch(() => setNotice('Your browser is ready, but playback needs a tap on the video. Press Play to begin.'));
}
function renderVideo(data) {
  currentStreams = data.streams || [];
  document.querySelector('#videoTitle').textContent = data.title || 'Untitled video';
  document.querySelector('#videoUploader').textContent = data.uploader || 'Uploader unavailable';
  document.querySelector('#videoDuration').textContent = formatDuration(data.duration);
  details.classList.remove('hidden');
  qualitySelect.replaceChildren();

  currentStreams.forEach((stream, index) => {
    const option = document.createElement('option');
    option.value = String(index);
    option.textContent = `${stream.resolution || 'Video'} · ${stream.format || 'Unknown format'}`;
    qualitySelect.append(option);
  });

  if (!currentStreams.length) {
    player.pause();
    player.removeAttribute('src');
    player.classList.remove('visible');
    emptyPlayer.classList.remove('hidden');
    setNotice(data.notice || 'This video has no browser-playable progressive stream yet.');
    return;
  }
  qualitySelect.value = '0';
  playStream(0);
  setNotice('Video extracted on your device. Choose a quality or press play.');
}
form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const url = urlInput.value.trim();
  if (!url) return;
  showLoading(true);
  details.classList.add('hidden');
  setNotice('Contacting the local NewPipe Extractor…');
  try {
    const response = await fetch('/api/extract', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ url })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error || 'Could not extract this video.');
    renderVideo(result);
  } catch (error) {
    setNotice(error.message || 'Something went wrong while getting this video.');
  } finally {
    showLoading(false);
  }
});
qualitySelect.addEventListener('change', () => playStream(Number(qualitySelect.value)));
document.querySelector('#homeNav').addEventListener('click', () => {
  player.pause(); player.removeAttribute('src'); player.classList.remove('visible');
  emptyPlayer.classList.remove('hidden'); details.classList.add('hidden');
  setNotice('Back to your cozy HuggleTube home.');
});
document.querySelector('#focusNav').addEventListener('click', () => {
  document.body.classList.toggle('focus-mode');
  setNotice('Cozy mode is a little visual change. Enjoy your video!');
});
checkHealth();