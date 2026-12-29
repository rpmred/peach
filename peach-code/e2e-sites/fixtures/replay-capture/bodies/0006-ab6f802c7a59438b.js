(function(){
  var host=document.getElementById('promo-host');
  if(host&&host.attachShadow){
    var root=host.attachShadow({mode:'open'});
    root.innerHTML='<p data-shadow-badge="1">Offline archive verified: compare all three plans.</p>';
  }
  var banner=document.getElementById('cookie-banner');
  var status=document.getElementById('cookie-choice');
  var ess=document.getElementById('btn-essential');
  var acc=document.getElementById('btn-accept-all');
  if(ess)ess.onclick=function(){if(banner)banner.hidden=true;if(status)status.textContent='Essential cookies only';};
  if(acc)acc.onclick=function(){if(banner)banner.hidden=true;if(status)status.textContent='All cookies accepted';};
})();
