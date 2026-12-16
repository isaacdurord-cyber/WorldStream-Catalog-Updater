package com.worldstream.tv;

final class ShuttlePage {
  static final String SCRIPT = """
      (() => {
        if (window.__worldTV) return;
        const style = document.createElement('style');
        style.id='ws-light';
        style.textContent =
          'html,body,[class*=overflow-y],[role=dialog]{scroll-behavior:auto!important}' +
          '[class*=backdrop-blur],header,nav,dialog,[role=dialog]{backdrop-filter:none!important;-webkit-backdrop-filter:none!important}' +
          'a,img,button,[class*=transition]{transition-duration:0s!important}' +
          '[class*=animate-pulse],[class*=animate-ping],[class*=marquee]{animation:none!important}' +
          '[class*=shadow-],a img{box-shadow:none!important}' +
          'a img[loading=lazy]{content-visibility:auto}' +
          '[class*=blur-]:not([class*=backdrop]){transition:none!important}';
        (document.head || document.documentElement).appendChild(style);
        // Work in viewport coordinates. A details dialog may lock the document behind it.
        let last=null, until=0;
        function scroller(x,y,dx,dy,byPage) {
          const horizontal=!!dx, change=dx||dy;
          const edge=change<0?-1:1;
          const width=innerWidth, height=innerHeight;
          const px=Math.min(.95,Math.max(.05,x))*width;
          const py=Math.min(.92,Math.max(.08,y))*height;
          const now=performance.now();
          function can(el){
            return horizontal ? el.scrollWidth>el.clientWidth+1 : el.scrollHeight>el.clientHeight+1;
          }
          function apply(el){
            const k=horizontal?'scrollLeft':'scrollTop';
            const old=el[k];
            const size=horizontal?el.clientWidth:el.clientHeight;
            const delta=byPage ? edge*size*.78 : change*(horizontal?width:height);
            el[k]=old+Math.round(delta);
            if(Math.abs(el[k]-old)<.25)return false;
            last=el;until=now+160;return true;
          }
          if(last && !byPage && now<until && last.isConnected && can(last) && apply(last))return true;
          last=null;
          const doc=document.scrollingElement;
          const seen=new Set();
          let modal=null;
          const candidates=[];
          function scan(cx,cy) {
            const hit=document.elementFromPoint(cx,cy);
            if(!hit)return;
            const top=hit.closest('dialog[open],[role=dialog],[aria-modal=true],[data-radix-dialog-content]');
            if(top && !modal){ modal=top; candidates.length=0;seen.clear(); }
            if(modal && !modal.contains(hit))return;
            for(let el=hit;el && el!==doc;el=el.parentElement) {
              if(seen.has(el))break;
              seen.add(el);
              if(can(el) && /auto|scroll|overlay/.test(getComputedStyle(el)[horizontal?'overflowX':'overflowY']))candidates.push(el);
              if(el===modal)break;
            }
          }
          scan(px,py);
          scan(width*.5,height*.54);
          if(!candidates.length){scan(width*.72,height*.68);scan(width*.28,height*.68);}
          if(!candidates.length && modal){
            const list=modal.querySelectorAll('main,section,article,div,ul');
            for(let i=0;i<Math.min(list.length,100);i++){
              const el=list[i];
              if(el.clientHeight>60 && can(el) && /auto|scroll/.test(getComputedStyle(el)[horizontal?'overflowX':'overflowY']))candidates.push(el);
            }
          }
          if(!modal && doc && can(doc) && !/hidden|clip/.test(getComputedStyle(doc)[horizontal?'overflowX':'overflowY']))candidates.push(doc);
          for(const el of candidates)if(apply(el))return true;
          return false;
        }
        // Never change language, descriptive audio, or an explicit choice made during playback.
        const tried=new WeakSet();
        let support=0;
        function prefer(v){
          const list=v.audioTracks;
          if(!list||list.length<2||tried.has(v)||!support)return;
          const tracks=Array.from(list);
          const active=tracks.find(t=>t.enabled);
          if(!active||!active.language||!['main','alternative',''].includes(active.kind))return;
          function rank(t){
            if(t.language!==active.language||!['main','alternative',''].includes(t.kind))return -1;
            if(/atmos|eac3.joc/i.test(t.label))return support&4 ? 3 : -1;
            if(/5[.]1|6 channels|surround/i.test(t.label))return support&11 ? 2 : -1;
            return 0;
          }
          const best=tracks.reduce((a,b)=>rank(b)>rank(a)?b:a,active);
          if(best===active||rank(best)<1)return;
          tried.add(v);
          try{best.enabled=true;if(best.enabled)active.enabled=false;}catch(e){active.enabled=true;}
        }
        function observe(e){if(e.target instanceof HTMLVideoElement)prefer(e.target);}
        document.addEventListener('loadedmetadata',observe,true);
        document.addEventListener('playing',observe,true);
        window.__worldTV={scroll:scroller,setAudio(flags){
          support=flags;
          document.querySelectorAll('video').forEach(prefer);
        }};
      })()
      """;
}