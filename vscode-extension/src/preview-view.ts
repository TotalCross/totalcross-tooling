/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as vscode from 'vscode';
import {randomBytes} from 'crypto';
import {deflateSync} from 'zlib';
import {Pixels} from './preview-wire';

// Compatibility only. The interactive path transfers the binary buffer directly.
function png(frame: Pixels): string {
    const {width, height, rgba} = frame;
    const stride = 4 * width;
    const bytes = Buffer.from(rgba);
    const rows = Buffer.alloc((stride + 1) * height);
    for (let y = 0; y < height; y++) bytes.copy(rows, y * (stride + 1) + 1, y * stride, (y + 1) * stride);
    function chunk(name: string, data: Buffer): Buffer {
        const b = Buffer.alloc(data.length + 12);
        b.writeUInt32BE(data.length);
        b.write(name, 4);
        data.copy(b, 8);
        let crc = -1;
        for (let i = 4; i < b.length - 4; i++) {
            crc ^= b[i];
            for (let j = 0; j < 8; j++) crc = (crc >>> 1) ^ ((crc & 1) ? 0xedb88320 : 0);
        }
        b.writeUInt32BE((~crc) >>> 0, b.length - 4);
        return b;
    }
    const header = Buffer.alloc(13);
    header.writeUInt32BE(width);
    header.writeUInt32BE(height, 4);
    header[8] = 8;
    header[9] = 6;
    return 'data:image/png;base64,' + Buffer.concat([Buffer.from('89504e470d0a1a0a', 'hex'),
        chunk('IHDR', header), chunk('IDAT', deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]).toString('base64');
}

/** One posted frame and one replaceable pending frame. Controls never wait behind an animation. */
export class PreviewView implements vscode.Disposable {
    private revision = 0;
    private latest?: Pixels;
    private profile?: readonly number[];
    private intent?: {type: string; revision: number; workspace: string; className: string; manual: boolean};
    private rejected = -1;
    private serial = 0;
    private busy?: number;
    private ready = false;
    private fallback = false;
    private status = 'Opening Java project…';
    private problem?: 'compilation' | 'reload';
    private readonly listener: vscode.Disposable;
    private readonly visibility: vscode.Disposable;

    constructor(readonly panel: vscode.WebviewPanel, private readonly action: (message: any) => void) {
        const web = panel.webview;
        web.options = {enableScripts: true, localResourceRoots: []};
        this.listener = web.onDidReceiveMessage(message => {
            if (message?.type === 'ready') {
                this.ready = true;
                this.busy = undefined;
                if (this.intent) void web.postMessage(this.intent);
                this.note(this.status, this.problem);
                this.flush();
            } else if (message?.type === 'ack' && this.busy === message.serial) {
                if (message.fallback) this.fallback = true;
                else if (this.serial === message.serial) this.latest = undefined;
                this.busy = undefined;
                this.flush();
            } else if (message?.command === 'pointer' || message?.command === 'key') {
                if (message.revision === this.revision && this.rejected !== this.revision) this.action(message);
            } else if (message?.command) this.action(message);
        });
        this.visibility = panel.onDidChangeViewState(() => {
            if (panel.visible) this.flush();
            else if (this.ready) void web.postMessage({type: 'release-input'});
        });
        web.html = html();
    }

    begin(revision: number, workspace: string, className: string, manual = false): void {
        if (revision < this.revision) return;
        if (revision !== this.revision) {
            this.problem = undefined;
            this.status = className || 'Opening Java project…';
        }
        this.revision = revision;
        this.latest = undefined;
        this.intent = {type: 'intent', revision, workspace, className, manual};
        if (this.ready) void this.panel.webview.postMessage(this.intent);
    }

    note(text: string, problem?: 'compilation' | 'reload'): void {
        if (this.rejected === this.revision && !problem) return;
        if (problem) {
            this.rejected = this.revision;
            this.latest = undefined;
        }
        this.status = text;
        this.problem = problem;
        if (this.ready) void this.panel.webview.postMessage({type: 'status', text, problem, revision: this.revision});
    }

    offer(frame: Pixels, revision: number, profile?: readonly number[]): void {
        if (revision !== this.revision || revision === this.rejected) return;
        this.latest = frame;
        this.profile = profile;
        this.problem = undefined;
        this.serial++;
        this.flush();
    }

    private flush(): void {
        if (!this.ready || this.busy || !this.latest || !this.panel.visible) return;
        const {width, height, density, rgba} = this.latest;
        const serial = this.busy = this.serial;
        const payload = this.fallback ? {png: png(this.latest)} : {rgba};
        void this.panel.webview.postMessage({type: 'frame', revision: this.revision, serial, width, height, density,
            logicalWidth: this.profile?.[0], logicalHeight: this.profile?.[1], ...payload})
            .then(ok => { if (!ok && this.busy === serial) this.busy = undefined; },
                () => { if (this.busy === serial) this.busy = undefined; });
    }

    dispose(): void { this.ready = false; this.latest = undefined; this.listener.dispose(); this.visibility.dispose(); }
}

// Local line icons inherit the workbench theme, including forced colors.
function tool(id: string, label: string, path: string, attributes = ''): string {
    return `<button id="${id}" title="${label}" aria-label="${label}" ${attributes}>
<svg viewBox="0 0 24 24" width="17" height="17" aria-hidden="true" fill="none"
 stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="${path}"/></svg></button>`;
}

function html(): string {
    const nonce = randomBytes(16).toString('hex');
    return `<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'nonce-${nonce}'; script-src 'nonce-${nonce}'">
<style nonce="${nonce}">
body{padding:0;margin:0;font:var(--vscode-font-size) var(--vscode-font-family);color:var(--vscode-foreground)}
header{display:flex;align-items:center;gap:2px;padding:4px 6px;border-bottom:1px solid var(--vscode-panel-border);position:relative}
#status{flex:1;min-width:0;overflow-wrap:anywhere;padding-inline:4px;font-weight:500}
button{font:inherit;cursor:pointer;color:inherit;background:none;border:none;border-radius:4px;padding:5px 9px}
header>button{display:grid;place-items:center;width:28px;height:28px;flex-shrink:0;padding:0}
button:hover,button[aria-expanded=true]{background:var(--vscode-toolbar-hoverBackground)}
button:focus-visible{outline:1px solid var(--vscode-focusBorder);outline-offset:-1px}
#actions{position:absolute;z-index:2;top:100%;right:6px;padding:4px;border:1px solid var(--vscode-menu-border,var(--vscode-contrastBorder,transparent));border-radius:5px;background:var(--vscode-menu-background,var(--vscode-editor-background));color:var(--vscode-menu-foreground);box-shadow:0 2px 8px var(--vscode-widget-shadow)}
#actions button{display:block;text-align:left;width:100%}
#actions button:hover,#actions button:focus-visible{background:var(--vscode-menu-selectionBackground);color:var(--vscode-menu-selectionForeground)}
#problems{background:var(--vscode-button-secondaryBackground);color:var(--vscode-button-secondaryForeground)}
#problems:hover{background:var(--vscode-button-secondaryHoverBackground)}
#stale{display:none;padding:8px 12px;color:var(--vscode-inputValidation-errorForeground,var(--vscode-foreground));background:var(--vscode-inputValidation-errorBackground);border-block:1px solid var(--vscode-inputValidation-errorBorder);font:var(--vscode-font-size) var(--vscode-font-family)}
#stale[hidden]{display:none}#stale:not([hidden]){display:flex;align-items:center;gap:10px;flex-wrap:wrap}
#stale strong{font-weight:600}#detail{flex-basis:100%;overflow-wrap:anywhere;white-space:pre-wrap}
#feedback{position:absolute;right:8px;top:6px;pointer-events:none;z-index:1}
#feedback:not(:empty){padding:4px 8px;border-radius:4px;background:var(--vscode-badge-background);color:var(--vscode-badge-foreground);box-shadow:0 1px 4px var(--vscode-widget-shadow)}
#stage{position:relative}canvas{display:block;margin:0 auto;width:var(--logical-width);max-width:100%;height:auto;touch-action:none}
body[data-state="error"] canvas{filter:grayscale(.45) brightness(.68)}
body:not([data-state="current"]) #stage{pointer-events:none}
@media (forced-colors:active){body[data-state="error"] canvas{filter:grayscale(1);outline:2px solid CanvasText}}
#keyboard{position:absolute;top:0;left:50%;width:1px;height:1px;opacity:0;pointer-events:none;padding:0;border:0}
#keyboard:focus-visible+canvas{outline:1px solid var(--vscode-focusBorder);outline-offset:-1px}
body[data-state="error"] #frame{pointer-events:none}
</style></head><body data-state="waiting"><header><span id="status" role="status"></span>
${tool('refresh', 'Refresh', 'M20 5v6h-6 M20 11a8 8 0 1 0-2 7')}
${tool('build', 'Build project', 'M3 5l4-3 10 8-4 5-5-6-2 2-4-3z M12 14l-7 8-3-3 7-8 M17 10l4 3-4 5-4-3')}
${tool('diagnostics', 'Preview diagnostics', 'M3 4h18v16H3z M7 9l3 3-3 3 M13 15h4')}
${tool('more', 'More actions', 'M5 12h.5 M12 12h.5 M19 12h.5', 'aria-controls="actions" aria-expanded="false"')}
<div id="actions" role="group" aria-label="More actions" hidden>
<button id="openConfig">Preview configuration</button><button id="selectMain">Select MainWindow</button>
</div></header>
<div id="stale" role="alert" aria-live="assertive" hidden><strong></strong><div id="detail"></div><span>Showing the last successful preview.</span><button id="problems">Show Problems</button></div>
<div id="stage"><span id="feedback" role="status" aria-live="polite"></span>
<textarea id="keyboard" aria-label="TotalCross Live Preview keyboard" autocomplete="off" autocapitalize="off" spellcheck="false" disabled></textarea>
<canvas width="1" height="1" id="frame" aria-label="TotalCross Live Preview"></canvas></div>
<script nonce="${nonce}">
const api=acquireVsCodeApi(), canvas=document.getElementById('frame'), ctx=canvas.getContext('2d');
let revision=0, rejected=-1, selection='';
const keyboard=document.getElementById('keyboard');
const feedback=document.getElementById('feedback');
let manual=false, feedbackTimer;
function clearFeedback(){clearTimeout(feedbackTimer);feedback.textContent='';}
const pointers=new Map();
const more=document.getElementById('more'), actions=document.getElementById('actions');
function menu(open,restore=false){
 actions.hidden=!open;
 more.setAttribute('aria-expanded',String(open));
 if(open)actions.firstElementChild.focus();
 else if(restore)more.focus();
}
more.onclick=()=>menu(actions.hidden);
document.addEventListener('keydown',e=>{
 if(actions.hidden)return;
 if(e.key==='Escape'){e.preventDefault();menu(false,true);}
 if(e.key==='ArrowDown'||e.key==='ArrowUp'){
   e.preventDefault();
   const items=[...actions.children], step=e.key==='ArrowDown'?1:-1;
   items[(items.indexOf(document.activeElement)+step+items.length)%items.length].focus();
 }
});
for(const type of ['pointerdown','focusin'])document.addEventListener(type,e=>{
 if(!actions.hidden&&!actions.contains(e.target)&&!more.contains(e.target))menu(false);
});
for(const [id,command] of [['refresh','refresh'],['build','build'],['openConfig','extension.previewOpenConfig'],['selectMain','extension.previewSelectMainWindow'],['diagnostics','extension.previewDiagnostics']]){
 document.getElementById(id).onclick=()=>{if(!actions.hidden)menu(false,true);api.postMessage({command});};
}
function state(value,problem){
 if(document.body.dataset.state===value && !problem)return;
 document.body.dataset.state=value;
 const stale=document.getElementById('stale');
 stale.hidden=!problem;
 if(problem){
   const action=document.getElementById('problems');
   const compilation=problem==='compilation';
   action.textContent=compilation?'Show Problems':'Preview diagnostics';
   action.onclick=()=>api.postMessage({command:compilation?'showProblems':'extension.previewDiagnostics'});
   stale.querySelector('strong').textContent=problem==='compilation'?'Compilation failed':'Preview unavailable';
   stale.querySelector('span').textContent=value==='error'?'Showing the last successful preview.':'No preview available yet.';
 }
 if(value!=='current')releaseInput();
 keyboard.disabled=value!=='current';
}
function releaseInput(){releaseKeys();for(const [id,values] of pointers){api.postMessage({command:'pointer',revision,values:[values[0],values[1],values[2],false]});if(canvas.hasPointerCapture(id))canvas.releasePointerCapture(id);}pointers.clear();keyboard.blur();}
window.addEventListener('message',async ({data:m})=>{
 if(m.type==='release-input')releaseInput();
 if(m.type==='intent' && m.revision>=revision){
   clearFeedback();
   manual=m.manual;
   revision=m.revision;
   if(document.getElementById('stale').hidden)state('waiting');
   selection=m.className;
   if(selection)document.getElementById('status').textContent=selection;
   api.setState({workspace:m.workspace,presentation:{className:m.className}});
 }
 if(m.type==='status' && m.revision===revision){
   document.getElementById('status').textContent=m.problem?selection||'TotalCross':m.text;
   if(m.problem){
     document.getElementById('detail').textContent=m.text;
     clearFeedback();
     rejected=revision;
     state(canvas.dataset.generation?'error':'unavailable',m.problem);
   }
 }
 if(m.type!=='frame')return;
 const ack={type:'ack',serial:m.serial};
 try{
   if(m.revision!==revision)return;
   let image;
   if(m.png){image=new Image(); image.src=m.png; await image.decode();}
   else if(!(m.rgba instanceof ArrayBuffer)){ack.fallback=true;return;}
   else image=new ImageData(new Uint8ClampedArray(m.rgba),m.width,m.height);
   if(revision!==m.revision||revision<=rejected)return;
   if(canvas.width!==m.width||canvas.height!==m.height){canvas.width=m.width;canvas.height=m.height;}
   const density=Number.isFinite(m.density)&&m.density>0?m.density:1;
   const logicalWidth=m.logicalWidth||Math.max(1,Math.round(m.width/density));
   const logicalHeight=m.logicalHeight||Math.max(1,Math.round(m.height/density));
   if(canvas.dataset.logicalWidth!==String(logicalWidth)||canvas.dataset.logicalHeight!==String(logicalHeight)){
     canvas.style.setProperty('--logical-width',logicalWidth+'px');
     canvas.style.aspectRatio=logicalWidth+' / '+logicalHeight;
     canvas.dataset.logicalWidth=String(logicalWidth);
     canvas.dataset.logicalHeight=String(logicalHeight);
   }
   if(m.png)ctx.drawImage(image,0,0);else ctx.putImageData(image,0,0);
   canvas.dataset.generation=String(revision);
   canvas.dataset.format=m.png?'png':'rgba';
   state('current');
   if(manual){
     manual=false;
     feedback.textContent='Refreshed';
     feedbackTimer=setTimeout(clearFeedback,1500);
   }
 }finally{api.postMessage(ack);}
});
function point(e,down){
 const r=canvas.getBoundingClientRect();
 const at=(p,origin,extent,size)=>Math.max(0,Math.min(size-1,Math.floor((p-origin)*size/extent)));
 const x=at(e.clientX,r.left,r.width,Number(canvas.dataset.logicalWidth));
 const y=at(e.clientY,r.top,r.height,Number(canvas.dataset.logicalHeight));
 const button=pointers.get(e.pointerId)?.[2]??Math.max(0,e.button);
 const values=[x,y,button,down];
 if(down!==undefined)api.postMessage({command:'pointer',revision,values});
 return values;
}
canvas.onpointerdown=e=>{if(document.body.dataset.state!=='current')return;e.preventDefault();keyboard.focus({preventScroll:true});canvas.setPointerCapture(e.pointerId);pointers.set(e.pointerId,point(e,true));};
// SDK 7.3.0 accepts press and release only. Never translate a drag into repeated presses.
canvas.onpointermove=e=>{if(pointers.has(e.pointerId))pointers.set(e.pointerId,point(e));};
canvas.onpointerup=canvas.onpointercancel=e=>{if(pointers.has(e.pointerId)){point(e,false);pointers.delete(e.pointerId);}};
canvas.oncontextmenu=e=>e.preventDefault();
const held=new Map();
const special=new Map([
 ['PageUp',-1000],['PageDown',-1001],['Home',-1002],['End',-1003],
 ['ArrowUp',-1004],['ArrowDown',-1005],['ArrowLeft',-1006],['ArrowRight',-1007],
 ['Insert',-1008],['Enter',-1009],['Backspace',-1011],['Escape',-1012],['Delete',-1013]
]);
function key(code,down,modifiers){api.postMessage({command:'key',revision,values:[code,down,modifiers]});}
function releaseKeys(){
 for(const [code,mask] of held.values())key(code,false,mask);
 held.clear();
 composing=false;
 keyboard.value='';
}
function character(value){
 if(!value||value.length!==1)return;
 const c=value.charCodeAt(0);
 if(c>=32 && (c<127||c>=160) && !(c>=0xd800 && c<=0xdfff))return c;
}
let composing=false;
// Chromium only starts an IME session on an editable target. Leave the
// preedit text there until commit. The SDK owns the actual text and cursor.
function commitText(value){
 keyboard.value='';
 if(document.body.dataset.state!=='current')return;
 for(const ch of value.normalize('NFC')){
   const c=character(ch);
   if(c!==undefined){key(c,true,0);key(c,false,0);}
 }
}
keyboard.addEventListener('compositionstart',()=>{
 composing=document.body.dataset.state==='current';
});
keyboard.addEventListener('compositionend',e=>{
 if(!composing)return;
 composing=false;
 commitText(e.data||'');
});
keyboard.oninput=e=>{
 if(composing||e.isComposing)return;
 // Layouts may insert text without a printable keydown. Ignore clipboard
 // and composition updates. Printable keydowns cancel the default insertion.
 if(e.inputType==='insertText')commitText(keyboard.value);
 else keyboard.value='';
};
keyboard.onkeydown=keyboard.onkeyup=e=>{
 if(document.body.dataset.state!=='current')return;
 // Physical identity survives a Shift release before the corresponding keyup.
 const id=e.code||e.keyCode||e.key;
 const previous=held.get(id);
 if(e.type==='keyup'){
   if(previous){held.delete(id);key(previous[0],false,previous[1]);}
   return;
 }
 if(composing||e.isComposing||e.keyCode===229||e.metaKey)return;
 const altGraph=e.getModifierState?.('AltGraph');
 if(e.ctrlKey&&!altGraph)return;
 // Tab stays available to move focus out of the webview.
 const printable=character(e.key);
 const code=printable??special.get(e.key)??(!e.key&&e.keyCode===8?-1011:undefined);
 if(code===undefined)return;
 // Edit rejects text with ALT or CONTROL set. AltGr and Option can produce text.
 const mask=(e.shiftKey?4:0)|(printable===undefined&&e.altKey?1:0);
 e.preventDefault();
 if(previous&&(previous[0]!==code||previous[1]!==mask))key(previous[0],false,previous[1]);
 held.set(id,[code,mask]);
 key(code,true,mask);
};
keyboard.onblur=releaseInput;
api.postMessage({type:'ready'});
</script></body></html>`;
}
