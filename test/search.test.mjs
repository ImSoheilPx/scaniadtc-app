import test from 'node:test';
import assert from 'node:assert/strict';
import {catalogFilter,createIndex,rank} from '../src/search.mjs';
import {copy,languages} from '../src/i18n.mjs';

const categories=[{id:'ems',system:'EMS'},{id:'tpm',system:'TPM'}];
const faults=[
 {id:'1',category:'ems',code:'49516',title:'SCANIA EMS 49516',text:{en:'Loss of fuel pressure',fa:'افت فشار سوخت',ru:'Давление топлива'}},
 {id:'2',category:'tpm',code:'49516',title:'SCANIA TPM 49516',text:{en:'Tire pressure',fa:'فشار تایر',ru:'Давление в шинах'}}
];
const model={idf:{fuel:2,pressure:1},weights:{ems:{fuel:4}}};
test('shared numeric codes resolve to the requested ECU when specified',()=>{
 const index=createIndex(faults,categories,'fa');
 assert.deepEqual(rank(index,model,'EMS۴۹۵۱۶').map(x=>x.id),['1']);
 assert.equal(rank(index,model,'۴۹۵۱۶').length,2);
 assert(catalogFilter(faults[0],'EMS','EMS۴۹۵۱۶','fa'));
});
test('offline assistant ranks Persian symptoms and drops irrelevant input',()=>{
 const index=createIndex(faults,categories,'fa');
 assert.equal(rank(index,model,'افت فشار سوخت')[0].id,'1');
 assert.deepEqual(rank(index,model,'xyzzy'),[]);
});
test('critical strings are available in all supported languages',()=>{
 for(const lang of Object.keys(languages)){
  const strings=copy(lang);
  assert.equal(Object.keys(strings).length,Object.keys(copy('en')).length);
  assert(strings.update_failed&&strings.searchExample&&strings.downloadTitle);
 }
});
