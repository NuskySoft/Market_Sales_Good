// Administrative tool: do NOT run against a real account without verified request.
// Requires firebase-admin and Application Default Credentials for the chosen project.
import { initializeApp, applicationDefault } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore } from 'firebase-admin/firestore';
import { parseArgs } from 'node:util';

const { values: opt } = parseArgs({options:{
  project:{type:'string'},uid:{type:'string'},email:{type:'string'},
  phase:{type:'string',default:'inspect'},confirm:{type:'string'},
  'billing-cleared':{type:'boolean',default:false},
  'identity-verified':{type:'boolean',default:false}
}});
if (!/^[a-z][a-z0-9-]{4,62}$/.test(opt.project??'') ||
    !/^[A-Za-z0-9_-]{1,128}$/.test(opt.uid??'') ||
    !opt.email || !['inspect','freeze','purge'].includes(opt.phase))
  throw new Error('Required: --project PROJECT --uid UID --email EMAIL [--phase inspect|freeze|purge]');
const uid=opt.uid;
const mutating=opt.phase!=='inspect';
if(mutating && (!opt['identity-verified'] || !opt['billing-cleared'] ||
    opt.confirm!==opt.project+'/'+uid))
  throw new Error('Verified identity, billing review and exact --confirm PROJECT/UID required.');
if (!!process.env.FIRESTORE_EMULATOR_HOST !== !!process.env.FIREBASE_AUTH_EMULATOR_HOST)
  throw new Error('Use both emulators or neither; refusing mixed environment.');
const emulator=Boolean(process.env.FIRESTORE_EMULATOR_HOST);
if(mutating && !emulator && process.env.MS_ALLOW_ACCOUNT_ADMIN!=='yes')
  throw new Error('Real mutation requires deliberate MS_ALLOW_ACCOUNT_ADMIN=yes.');
const app=initializeApp(emulator?{projectId:opt.project}:{projectId:opt.project,credential:applicationDefault()});
const auth=getAuth(app), db=getFirestore(app);
const collections=[
  ['categorias','userId'],['articulos','userId'],['mercadillos','userId'],
  ['empresa','userId'],['recibos','idUsuario'],['lineas_venta','idUsuario'],
  ['LineasGastos','idUsuario'],['saldosGuardados','idUsuario'],['stock_movements','idUsuario']
];
const direct=['usuarios','account_data_state','healthchecks'];
const normalize=s=>String(s??'').trim().toLowerCase();
async function account(){
  const u=await auth.getUser(uid);
  if(normalize(u.email)!==normalize(opt.email)) throw new Error('UID/email mismatch; no operation.');
  return u;
}
async function inspect(){
  const counts={};
  for(const [name,owner] of collections)
    counts[name]=(await db.collection(name).where(owner,'==',uid).count().get()).data().count;
  for(const name of direct)
    counts[name]=(await db.collection(name).doc(uid).get()).exists?1:0;
  return counts;
}
async function assertFlat(ref){
  if((await ref.listCollections()).length) throw new Error('Unexpected subcollection: stop and audit '+ref.path);
}
async function deleteOwned(name,owner){
  const q=db.collection(name).where(owner,'==',uid).limit(100);
  while(true){
    const snapshot=await q.get();
    if(snapshot.empty) break;
    for(const doc of snapshot.docs) await assertFlat(doc.ref);
    const batch=db.batch();
    for(const doc of snapshot.docs){
      if(doc.get(owner)!==uid) throw new Error('Unexpected owner');
      batch.delete(doc.ref,{lastUpdateTime:doc.updateTime});
    }
    await batch.commit();
  }
}
try {
  const u=await account();
  console.log(JSON.stringify({project:opt.project,phase:opt.phase,emulator,disabled:u.disabled,counts:await inspect()},null,2));
  if(opt.phase==='freeze'){
    // Disable sign-in, revoke refresh tokens, and allow existing ID tokens to expire.
    await auth.updateUser(uid,{disabled:true});
    await auth.revokeRefreshTokens(uid);
    console.log('Frozen. Wait at least 65 minutes after tokensValidAfterTime before purge.');
  } else if(opt.phase==='purge'){
    const frozen=await account();
    const since=Date.parse(frozen.tokensValidAfterTime??'');
    if(!frozen.disabled || !Number.isFinite(since) || Date.now()-since<65*60*1000)
      throw new Error('Freeze first and wait at least 65 minutes. No purge performed.');
    for(const name of direct) await assertFlat(db.collection(name).doc(uid));
    // Check all collection refs for unexpected nested collections before any deletion.
    for(const [name,owner] of collections){
      const snapshot=await db.collection(name).where(owner,'==',uid).get();
      for(const doc of snapshot.docs) await assertFlat(doc.ref);
    }
    for(const [name,owner] of collections) await deleteOwned(name,owner);
    // Keep Auth disabled until all business data and profile are removed and checked.
    for(const name of direct) await db.collection(name).doc(uid).delete();
    const remaining=await inspect();
    if(Object.values(remaining).some(n=>n!==0)) throw new Error('Remaining data. Auth remains disabled; review and retry.');
    await auth.deleteUser(uid);
    try { await auth.getUser(uid); throw new Error('Auth user still exists'); }
    catch(e){ if(e.code!=='auth/user-not-found') throw e; }
    console.log('Known Firestore collections and Firebase Auth deleted. Confirm external records and follow the runbook.');
  }
} catch(err){
  console.error('Operation stopped:',err.message);
  process.exitCode=1;
}
