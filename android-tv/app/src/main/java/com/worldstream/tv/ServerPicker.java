package com.worldstream.tv;

// Only visible server buttons and documented media controls. No native JS interface.
final class ServerPicker {
  static final String FRAME = """
      (() => {
        'use strict';
        if (window.parent===window) return;
        const site='https://shuttletv.pk';
        function send(type,value) {
          window.parent.postMessage({type:'ws:picker:'+type,value},site);
        }
        function options(){
          const all=Array.from(document.querySelectorAll('button,[role=button]')).filter(b=>b.offsetWidth&&b.offsetHeight&&!b.disabled);
          const entries=[];
          for(const grip of all){
            const label=grip.getAttribute('aria-label')||'';
            if(!label.startsWith('Move ')||!grip.title.startsWith('Drag to reorder '))continue;
            const name=label.slice(5).trim();
            const option=all.find(b=>b.textContent.trim()===name&&b!==grip);
            if(option&&name.length<=55&&!entries.some(t=>t.name===name))entries.push({name,option});
          }
          return entries.slice(0,24);
        }
        function toggle(){
          const buttons=Array.from(document.querySelectorAll('button,[role=button],select,[title]')).filter(b=>b.offsetWidth&&b.offsetHeight);
          let b=buttons.find(el=>/^(servers?|select a server|change server)$/i.test(el.getAttribute('aria-label')||el.title||''));
          if(!b){
            const index=buttons.findIndex(el=>el.title==='Powered by CineSrc');
            const cloud=buttons[index+1],after=buttons[index+2];
            if(index>=0 && cloud && after && !cloud.title&&!cloud.getAttribute('aria-label')&&!cloud.textContent.trim() &&
              ['Episodes','Subtitle settings','Player settings'].includes(after.getAttribute('aria-label')))b=cloud;
          }
          if(!b){
            const icon=buttons.find(el=>!el.title&&!el.getAttribute('aria-label')&&!el.textContent.trim()&&el.querySelector('svg[class*="scale-130"]'));
            if(icon&&buttons.some(el=>el.getAttribute('aria-label')==='Player settings'))b=icon;
          }
          if(!b)return false;
          b.click();return true;
        }
        let opened=false;
        window.addEventListener('message',event=>{
          if(event.source!==window.parent||event.origin!==site||!event.data)return;
          const cmd=event.data.type;
          if(cmd==='ws:picker:list'){
            if(!options().length)opened=toggle();
            let tries=0;
            const reply=()=>{
              const names=options().map(x=>x.name);
              if(!names.length&&++tries<9){setTimeout(reply,140);return;}
              send('names',names);
            };
            reply();
          }
          if(cmd==='ws:picker:cancel'&&opened){if(options().length)toggle();opened=false;}
          if(cmd==='ws:picker:choose'){
            const entry=options().find(x=>x.name===event.data.name);
            if(!entry)return;
            entry.option.click();
            setTimeout(()=>{if(options().length)toggle();opened=false;},350);
          }
        });
      })()
      """;
  static final String PAGE = """
      (() => {
       if(window.__wsPick)return;
       const origin='https://cinesrc.st';
       function player(){
         return Array.from(document.querySelectorAll('iframe')).find(f=>{
           try{return f.offsetWidth>0 && new URL(f.src,location.href).origin===origin;}catch(e){return false;}
         });
       }
       function send(data){
         const f=player();
         if(!f||!f.contentWindow)return false;
         f.contentWindow.postMessage(data,origin);return true;
       }
       const command=(command,args=[])=>send({type:'cinesrc:command',command,args});
       let pending='',timer=0;
       window.addEventListener('message',e=>{
         if(e.origin!==origin||e.source!==player()?.contentWindow||!e.data)return;
         const d=e.data;
         if(d.type==='ws:picker:names'&&Array.isArray(d.value))
           window.__wsPick.names=d.value.filter(x=>typeof x==='string'&&x.length<=55).slice(0,24);
         if(d.type==='cinesrc:response'&&pending){
           if(d.command==='getPaused'&&pending==='toggle'&&typeof d.result==='boolean'){
             pending='';command(d.result?'play':'pause');
           }else if(d.command==='getCurrentTime'&&(pending==='back'||pending==='forward')&&Number.isFinite(d.result)){
             const next=Math.max(0,d.result+(pending==='back'?-10:10));pending='';command('seek',[next]);
           }
         }
       });
       window.__wsPick={names:null,
        list(){this.names=null;return send({type:'ws:picker:list'});},
        cancel(){send({type:'ws:picker:cancel'});},
        choose(name){return send({type:'ws:picker:choose',name});},
        media(key){
          clearTimeout(timer);pending='';
          if(key==='play'||key==='pause')return command(key);
          pending=key;timer=setTimeout(()=>{pending='';},1800);
          return command(key==='toggle'?'getPaused':'getCurrentTime');
        }};
      })()
      """;
}