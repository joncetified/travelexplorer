const { before, after, beforeEach, test } = require('node:test');
const fs = require('node:fs');
const { initializeTestEnvironment, assertSucceeds, assertFails } = require('@firebase/rules-unit-testing');
const { doc, setDoc, getDoc, deleteDoc, serverTimestamp, collection, query, where, getDocs } = require('firebase/firestore');
let env;
before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-travel-explorer', firestore: { host: '127.0.0.1', port: 8080, rules: fs.readFileSync('firestore.rules', 'utf8') } });
});
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx=>{
    for(const {id,...place} of require('../scripts/catalog-initial.json')) await setDoc(doc(ctx.firestore(),'destinations',id),{...place,updatedAt:serverTimestamp()});
    await setDoc(doc(ctx.firestore(),'roles/editor'),{admin:true});
  });
});
after(async () => { await env?.cleanup(); });
function trip(overrides = {}) {
  return { title: 'Perjalanan Jawa', startDate: '2026-11-14', endDate: '2026-11-16', note: '', revision: 1,
    updatedAt: serverTimestamp(), stops: [{ destinationId: 'borobudur', date: '2026-11-14', note: '' }], ...overrides };
}
const own = () => env.authenticatedContext('alice').firestore();
test('owner can create, read, update and delete a trip', async () => {
  const ref = doc(own(), 'users/alice/trips/trip-one');
  await assertSucceeds(setDoc(ref, trip())); await assertSucceeds(getDoc(ref));
  await assertSucceeds(setDoc(ref, trip({ title: 'Rencana diperbarui', revision: 2 })));
  await assertSucceeds(deleteDoc(ref));
});
test('other user cannot read, overwrite or delete private trip', async () => {
  await assertSucceeds(setDoc(doc(own(),'users/alice/trips/one'),trip()));
  const ref = doc(env.authenticatedContext('bob').firestore(),'users/alice/trips/one');
  await assertFails(getDoc(ref)); await assertFails(setDoc(ref,trip())); await assertFails(deleteDoc(ref));
});
test('signed-out user cannot access user data', async () => {
  const db=env.unauthenticatedContext().firestore();
  await assertFails(setDoc(doc(db,'users/alice/trips/one'),trip()));
  await assertFails(getDoc(doc(db,'users/alice/favorites/bromo')));
});
test('favorites are scoped and destination must be known', async () => {
  const ref=doc(own(),'users/alice/favorites/bromo');
  await assertSucceeds(setDoc(ref,{destinationId:'bromo',createdAt:serverTimestamp()}));
  await assertFails(getDoc(doc(env.authenticatedContext('bob').firestore(),'users/alice/favorites/bromo')));
  await assertFails(setDoc(doc(own(),'users/alice/favorites/unknown'),{destinationId:'unknown',createdAt:serverTimestamp()}));
  await assertFails(setDoc(ref,{destinationId:'komodo',createdAt:serverTimestamp()}));
});
test('malformed and out-of-range itinerary stops are rejected', async () => {
  const ref=doc(own(),'users/alice/trips/one');
  await assertFails(setDoc(ref,trip({stops:[{destinationId:'bromo',date:'2026-11-17',note:''}]})));
  await assertFails(setDoc(ref,trip({stops:[{destinationId:'unknown',date:'2026-11-14',note:''}]})));
  await assertFails(setDoc(ref,trip({stops:[{destinationId:'bromo',date:'bad',note:''}]})));
  await assertFails(setDoc(ref,trip({stops:[{destinationId:'bromo',date:'2026-11-14',note:'a'.repeat(301)}]})));
});
test('all ten stop positions are validated, not just the first', async () => {
  const stops=Array.from({length:10},()=>({destinationId:'bromo',date:'2026-11-14',note:''}));
  await assertSucceeds(setDoc(doc(own(),'users/alice/trips/twenty'),trip({stops})));
  stops[9].destinationId='unknown';
  await assertFails(setDoc(doc(own(),'users/alice/trips/invalid-last'),trip({stops})));
  await assertFails(setDoc(doc(own(),'users/alice/trips/too-many'),trip({stops:Array(11).fill({destinationId:'bromo',date:'2026-11-14',note:''})})));
});
test('extra fields and stale revisions are rejected', async () => {
  const ref=doc(own(),'users/alice/trips/one');
  await assertFails(setDoc(ref,trip({isAdmin:true})));
  await assertSucceeds(setDoc(ref,trip()));
  await assertFails(setDoc(ref,trip()));
});
test('users cannot write arbitrary top-level collections', async () => {
  await assertFails(setDoc(doc(own(),'destinations/injected'),{name:'Fake destination'}));
  await assertFails(setDoc(doc(own(),'users/alice'),{role:'admin'}));
});

function place(overrides={}) {
  const {id,...data}=require('../scripts/catalog-initial.json')[0];
  return {...data,status:'draft',revision:1,updatedAt:serverTimestamp(),...overrides};
}
const editor=()=>env.authenticatedContext('editor').firestore();
test('admin can create draft, edit, publish and archive; stale edits denied',async()=>{
  const ref=doc(editor(),'destinations/new-place');
  await assertSucceeds(setDoc(ref,place()));
  await assertSucceeds(setDoc(ref,place({revision:2,status:'published'})));
  await assertFails(setDoc(ref,place({revision:2,status:'archived'})));
  await assertSucceeds(setDoc(ref,place({revision:3,status:'archived'})));
  await assertFails(deleteDoc(ref));
  await assertFails(setDoc(ref,place({revision:4,status:'draft'})));
});
test('guests see published catalog but cannot read drafts or unrestricted list',async()=>{
  await assertSucceeds(setDoc(doc(editor(),'destinations/private-draft'),place()));
  const db=env.unauthenticatedContext().firestore();
  await assertSucceeds(getDoc(doc(db,'destinations/bromo')));
  await assertSucceeds(getDocs(query(collection(db,'destinations'),where('status','in',['published','archived']))));
  await assertFails(getDoc(doc(db,'destinations/private-draft')));
  await assertFails(getDocs(collection(db,'destinations')));
});
test('traveler cannot publish or promote self; admin cannot read private itineraries',async()=>{
  await assertFails(setDoc(doc(own(),'destinations/new-place'),place()));
  await assertFails(setDoc(doc(own(),'roles/alice'),{admin:true}));
  await assertFails(setDoc(doc(editor(),'roles/editor'),{admin:true}));
  await assertSucceeds(setDoc(doc(own(),'users/alice/trips/private'),trip()));
  await assertFails(getDoc(doc(editor(),'users/alice/trips/private')));
});
test('only valid drafts can be created and only drafts deleted',async()=>{
  const ref=doc(editor(),'destinations/draft');
  await assertFails(setDoc(ref,place({source:'javascript:alert(1)'})));
  await assertFails(setDoc(ref,place({status:'published'})));
  await assertFails(setDoc(ref,place({highlights:['a','b','c','d']})));
  await assertSucceeds(setDoc(ref,place()));
  await assertSucceeds(deleteDoc(ref));
});
test('ten distinct dynamic catalog references fit rule access limits',async()=>{
  await env.withSecurityRulesDisabled(async ctx=>{
    for(let i=0;i<10;i++)await setDoc(doc(ctx.firestore(),`destinations/dynamic-${i}`),place({status:'published'}));
  });
  const stops=Array.from({length:10},(_,i)=>({destinationId:`dynamic-${i}`,date:'2026-11-14',note:''}));
  await assertSucceeds(setDoc(doc(own(),'users/alice/trips/dynamic'),trip({stops})));
});

