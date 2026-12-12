/**
 * A deploy swaps builds, and each build serves only its own hashed files. A
 * page fetched just before the swap then asks for a stylesheet or script that
 * is gone, and lands unstyled. Reload once when that happens while the page is
 * first loading. Never after: a later reload would stop the radio.
 *
 * Inline in <head>, ahead of the files it watches.
 */
export const STALE_BUILD_SCRIPT = `addEventListener("error",function(e){
var t=e.target,u=t&&(t.tagName==="LINK"?t.href:t.tagName==="SCRIPT"?t.src:"");
if(!u||u.indexOf("/assets/")<0||document.readyState==="complete")return;
try{var k="ew-stale-reload",last=Number(sessionStorage.getItem(k))||0;
if(Date.now()-last<60000)return;
sessionStorage.setItem(k,String(Date.now()));location.reload()}catch(_){}
},true);`;
