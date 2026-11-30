const fs=require('node:fs');
const {initializeTestEnvironment}=require('@firebase/rules-unit-testing');
const {initializeApp,deleteApp}=require('firebase/app');
const {getAuth,connectAuthEmulator,createUserWithEmailAndPassword,signInWithEmailAndPassword}=require('firebase/auth');
const {doc,setDoc,serverTimestamp}=require('firebase/firestore');
(async()=>{
  const projectId='demo-travel-explorer';
  const env=await initializeTestEnvironment({projectId,firestore:{host:'127.0.0.1',port:8080,rules:fs.readFileSync('firestore.rules','utf8')}});
  const app=initializeApp({projectId,apiKey:'emulator-only-key'});const auth=getAuth(app);connectAuthEmulator(auth,'http://127.0.0.1:9099',{disableWarnings:true});
  const email='admin-emulator@example.test',password='EmulatorOnly2026!';
  const user=await createUserWithEmailAndPassword(auth,email,password).catch(e=>{if(e.code==='auth/email-already-in-use')return signInWithEmailAndPassword(auth,email,password);throw e;});
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx=>{
    for(const {id,...place} of require('../scripts/catalog-initial.json')) await setDoc(doc(ctx.firestore(),'destinations',id),{...place,updatedAt:serverTimestamp()});
    await setDoc(doc(ctx.firestore(),'roles',user.user.uid),{admin:true});
  });
  await env.cleanup();await deleteApp(app);console.log('Emulator catalog and admin fixture ready. No cloud data changed.');
})().catch(e=>{console.error(e.code||e.message);process.exitCode=1;});
