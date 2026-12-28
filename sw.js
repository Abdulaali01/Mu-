// يحفظ التطبيق ليعمل بدون إنترنت
const CACHE='mawaqit-v11';
const CORE=['./','./index.html','./manifest.webmanifest','./data/countries.json','./icons/icon-192.png','./icons/icon-512.png',"./voice/asr.mp3","./voice/asr_10.mp3","./voice/asr_15.mp3","./voice/asr_30.mp3","./voice/asr_5.mp3","./voice/dhuhr.mp3","./voice/dhuhr_10.mp3","./voice/dhuhr_15.mp3","./voice/dhuhr_30.mp3","./voice/dhuhr_5.mp3","./voice/fajr.mp3","./voice/fajr_10.mp3","./voice/fajr_15.mp3","./voice/fajr_30.mp3","./voice/fajr_5.mp3","./voice/isha.mp3","./voice/isha_10.mp3","./voice/isha_15.mp3","./voice/isha_30.mp3","./voice/isha_5.mp3","./voice/jumuah.mp3","./voice/jumuah_10.mp3","./voice/jumuah_15.mp3","./voice/jumuah_30.mp3","./voice/jumuah_5.mp3","./voice/maghrib.mp3","./voice/maghrib_10.mp3","./voice/maghrib_15.mp3","./voice/maghrib_30.mp3","./voice/maghrib_5.mp3","./voice/u_asr.mp3","./voice/u_asr_s.mp3","./voice/u_dhuhr.mp3","./voice/u_dhuhr_s.mp3","./voice/u_fajr.mp3","./voice/u_fajr_s.mp3","./voice/u_isha.mp3","./voice/u_isha_s.mp3","./voice/u_jumuah.mp3","./voice/u_jumuah_s.mp3","./voice/u_maghrib.mp3","./voice/u_maghrib_s.mp3","./voice/u_pre_10.mp3","./voice/u_pre_15.mp3","./voice/u_pre_30.mp3","./voice/u_pre_5.mp3"];
self.addEventListener('install',e=>{e.waitUntil(caches.open(CACHE).then(c=>c.addAll(CORE)).then(()=>self.skipWaiting()))});
self.addEventListener('activate',e=>{e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim()))});
self.addEventListener('fetch',e=>{
  if(e.request.method!=='GET')return;
  const url=new URL(e.request.url);
  // الصفحة: من الشبكة أولاً ثم المحفوظ
  if(e.request.mode==='navigate'){e.respondWith(fetch(e.request).then(r=>{const cp=r.clone();caches.open(CACHE).then(c=>c.put('./index.html',cp));return r}).catch(()=>caches.match('./index.html')));return}
  if(url.origin!==location.origin&&!/fonts\.(googleapis|gstatic)\.com/.test(url.host))return;
  // باقي الملفات: المحفوظ أولاً ثم الشبكة
  e.respondWith(caches.match(e.request).then(m=>m||fetch(e.request).then(r=>{if(r.ok){const cp=r.clone();caches.open(CACHE).then(c=>c.put(e.request,cp))}return r})));
});
