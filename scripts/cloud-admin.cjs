// Operator-only utility. Never package OAuth credentials with the Android app.
const fs=require('node:fs');
const path=require('node:path');
process.chdir(path.resolve(__dirname,'..'));
const cliRoot=process.env.FIREBASE_TOOLS_DIR || 'C:/Users/LENOVO/AppData/Local/npm-cache/_npx/7750544ccf494d8b/node_modules/firebase-tools';
const auth=require(path.join(cliRoot,'lib/auth.js'));
const project=JSON.parse(fs.readFileSync('app/google-services.json','utf8')).project_info.project_id;
function value(v) {
  if(Array.isArray(v)) return {arrayValue:{values:v.map(value)}};
  if(typeof v==='boolean') return {booleanValue:v};
  if(typeof v==='number') return {integerValue:String(v)};
  return {stringValue:v};
}
(async()=>{
  const account=auth.getGlobalDefaultAccount();if(!account) throw Error('Login Firebase CLI dahulu.');
  const token=await auth.getAccessToken(account.tokens.refresh_token,['https://www.googleapis.com/auth/cloud-platform','https://www.googleapis.com/auth/firebase']);
  async function request(url,method='GET',body,allowExisting=false) {
    const res=await fetch(url,{method,headers:{Authorization:`Bearer ${token.access_token}`,'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined});
    const json=await res.json();if(allowExisting&&res.status===409)return null;
    if(!res.ok)throw Error(`${res.status}: ${json.error?.message || 'Request failed'}`);return json;
  }
  const base=`https://firestore.googleapis.com/v1/projects/${project}/databases/(default)/documents`;
  if(process.argv[2]==='import-catalog') {
    for(const {id,...place} of JSON.parse(fs.readFileSync('scripts/catalog-initial.json','utf8'))) {
      const fields=Object.fromEntries(Object.entries(place).map(([k,v])=>[k,value(v)]));fields.updatedAt={timestampValue:new Date().toISOString()};
      const result=await request(`${base}/destinations?documentId=${encodeURIComponent(id)}`,'POST',{fields},true);
      console.log(`${id}: ${result?'imported':'already exists; unchanged'}`);
    }
  } else if(process.argv[2]==='list-admins') {
    let next, ids=[];
    do {
      const result=await request(`${base}/roles?pageSize=100${next?'&pageToken='+encodeURIComponent(next):''}`);
      ids.push(...(result.documents||[]).filter(d=>d.fields?.admin?.booleanValue===true).map(d=>d.name.split('/').pop()));
      next=result.nextPageToken;
    } while(next);
    console.log(`Admin cloud aktif: ${ids.length}`);
    for(let start=0;start<ids.length;start+=100) {
      const result=await request(`https://identitytoolkit.googleapis.com/v1/projects/${project}/accounts:lookup`,'POST',{localId:ids.slice(start,start+100)});
      for(const user of result.users||[])console.log(user.email||'(akun tanpa email)');
    }
  } else if(['grant-admin','revoke-admin'].includes(process.argv[2])) {
    const email=process.argv[3];if(!email)throw Error('Berikan email akun aplikasi yang sudah terdaftar.');
    const result=await request(`https://identitytoolkit.googleapis.com/v1/projects/${project}/accounts:lookup`,'POST',{email:[email]});
    const user=result.users?.find(u=>u.email.toLowerCase()===email.toLowerCase());if(!user)throw Error('Akun belum terdaftar di aplikasi. Buat akun dahulu.');
    const admin=process.argv[2]==='grant-admin';
    await request(`${base}/roles/${user.localId}?updateMask.fieldPaths=admin`,'PATCH',{fields:{admin:{booleanValue:admin}}});
    console.log(`Role ${email}: ${admin?'Admin':'Traveler'}. Buka ulang halaman Akun.`);
  } else throw Error('Gunakan import-catalog | list-admins | grant-admin EMAIL | revoke-admin EMAIL');
})().catch(e=>{console.error(e.message);process.exitCode=1;});
