const {chromium}=require('playwright-core')
const {signup,submit,click,fill,row,list,key}=require('./members-ui.cjs')
const assert=require('node:assert/strict')
const contract=require('../frontend/src/contract.json')
const roles=['LEAD','DEVELOPER','REVIEWER'],project='Roles '+key
const email=r=>r.toLowerCase()+'.roles.'+key+'@example.com'
const nav=async(p,n)=>{await p.locator('nav button').filter({hasText:new RegExp('^'+n)}).click();await p.locator('.tabbar.operations').waitFor()}
const tab=(p,t)=>p.locator('.tabbar').getByText(t,{exact:true}).click()
async function pick(p,k){
 const f=p.locator('#field-'+k)
 await f.locator('option').nth(1).waitFor({state:'attached'})
 await f.selectOption({index:1})
}
async function runApproved(p,count){
   await nav(p,'17')
   if(!await p.locator('#field-analysisId').inputValue())await pick(p,'analysisId')
   await p.locator('form button.primary').first().click()
   await p.locator('.batch').waitFor()
   assert.equal(await p.locator('tbody tr').filter({hasText:'ACCEPTED'}).count(),count)
   const [res]=await Promise.all([p.waitForResponse(r=>r.request().method()==='POST'&&r.url().endsWith('/batch'),{timeout:50000}),click(p,'Chạy tất cả test đã duyệt')])
   assert.equal(res.status(),202)
   await p.locator('.batch [role=status]').filter({hasText:new RegExp('Hoàn tất.*'+count+'/'+count+'.*GitHub')}).waitFor({timeout:150000})
   const [d]=await Promise.all([p.waitForEvent('download'),click(p,'Tải báo cáo JSON')])
   const report=JSON.parse(require('fs').readFileSync(await d.path(),'utf8'))
   assert.equal(report.report.id,(await res.json()).batchId)
   assert.equal(report.errors,0)
   assert.equal(report.fail,count)

   return report
}
async function main(){
 const browser=await chromium.launch({channel:'msedge'})
 const pages=await Promise.all(roles.map(()=>browser.newPage()))
 const [lead,dev,review]=pages
 let active=lead
 const failures=[]
 try{
 for(const [i,p] of pages.entries()){
   active=p;p.setDefaultTimeout(8500)
   p.on('dialog',d=>d.accept())
   await signup(p,email(roles[i]),'UI '+roles[i])
 }
 active=lead
 await click(lead,'Tạo dự án');await fill(lead,'name',project);await submit(lead,201)
 for(const [i,p] of pages.entries()){
   active=p
   await list(p,'Danh sách dự án')
   await row(p,project).locator('button').click()
   await p.locator('.workspace').getByText(roles[i],{exact:true}).waitFor()
   await nav(p,'07')
   if(i===0){
     for(const role of roles.slice(1)){
       await tab(p,'Thêm thành viên');await fill(p,'email',email(role));await p.selectOption('#field-role',role);await submit(p,201)
     }
   }
   await list(p,'Danh sách thành viên')
   assert.equal(await p.locator('tbody tr').count(),3)
   assert.equal((await p.locator('tbody').innerText()).includes('@example.com'),i===0)
   await nav(p,'09');await tab(p,'Tạo đặc tả')
   for(const [k,v] of Object.entries({code:'SPEC-'+roles[i],title:'Draft '+roles[i],content:'Allow full withdrawal.'}))await fill(p,k,v)
   await submit(p,201)
   console.log(roles[i],'member visibility and draft creation OK')
 }
 active=lead
 await nav(lead,'08');await tab(lead,'Kết nối GitHub')
 await lead.selectOption('#field-provider','GITHUB')
 await fill(lead,'owner','NguyenBaAnh');await fill(lead,'name','SpecGuardAI')
 await submit(lead,201)
 active=dev
 await nav(dev,'08');await tab(dev,'Đồng bộ PR');await pick(dev,'repositoryId');await submit(dev)
 const version=async(p,t)=>{
   await nav(p,'10');await tab(p,t)
   const option=p.locator('#field-specVersionId option').filter({hasText:'SPEC-DEVELOPER'})
   await option.waitFor({state:'attached'})
   await p.selectOption('#field-specVersionId',{label:await option.textContent()})
 }
 await version(dev,'Thêm tiêu chí')
 await fill(dev,'code','AC-01');await fill(dev,'criterionText','Full withdrawal leaves zero.');await fill(dev,'position','1')
 await submit(dev,201)
 await tab(dev,'Gửi duyệt');await submit(dev)
 await tab(dev,'Phê duyệt');assert(await dev.locator('form button.primary').isDisabled())
 active=lead
 await version(lead,'Phê duyệt');await submit(lead)
 active=dev
 await nav(dev,'12');await tab(dev,'Cập nhật liên kết spec');await pick(dev,'prId')
 await dev.locator('.choice-list input').first().check();await submit(dev)
 await tab(dev,'Phân tích PR');
 await dev.selectOption('#strategy','RULE_BASED');await submit(dev,202)
 await dev.getByText(/Phân tích hoàn tất/).first().waitFor({timeout:45000})
 for(const [i,p] of pages.entries()){
   active=p
   await nav(p,'12');await tab(p,'Kết quả phân tích');await pick(p,'analysisId')
   await p.locator('form button.primary').first().click()
   await p.locator('.context-strip').getByText('CURRENT').waitFor()
   await nav(p,'15');await tab(p,'Quyết định review nội bộ')
   if(i===1)assert(await p.locator('form button.primary').isDisabled())
   else{
     await p.selectOption('#field-decision','COMMENTED')
     await fill(p,'note','UI test '+roles[i]);await submit(p,201)
   }
   console.log(roles[i],'review decision OK')
   await nav(p,'17');await tab(p,'Thêm test thủ công')
   await fill(p,'title','Withdrawal '+roles[i])
   await fill(p,'code','@Test void fullWithdrawal(){ assertEquals(0, demo.Withdrawal.remaining(100,100)); }')
   await fill(p,'data',JSON.stringify([{input:{balance:100,amount:100},expected:0,needsConfirmation:false}]))
   await p.locator('form .check input').check()
   await submit(p,201)
   if(p===dev){
     await tab(p,'Tạo revision mới')
     await fill(p,'title','Withdrawal DEVELOPER revised')
     await p.locator('form .check input').check()
     await submit(p,201)
     await tab(p,'Xác nhận / từ chối test')
     await p.locator('form').getByText(/Chức năng yêu cầu vai trò/).waitFor()
     assert(await p.locator('form button.primary').isDisabled())
     assert.equal(await p.locator('.selection').getByText(/Duyệt test/).count(),0)
     console.log('DEVELOPER created, revised and blocked from decisions')
     continue
   }
   await tab(p,'Xác nhận / từ chối test')
   await p.selectOption('#field-status','ACCEPTED')
   await p.locator('form .check input').check()
   await submit(p)
   console.log(roles[i],'test accepted')

 }
 active=dev
 const early=await runApproved(dev,2)
 assert(!early.rows.some(r=>r.testTitle.includes('DEVELOPER')))
 console.log('DEVELOPER batch excluded pending revision')
 active=review
 await nav(review,'17')
 if(!await review.locator('#field-analysisId').inputValue())await pick(review,'analysisId')
 await review.locator('form button.primary').click()
 await row(review,'PENDING').locator('button').click()
 await review.getByText(/Withdrawal DEVELOPER revised/).first().waitFor()
 await tab(review,'Xác nhận / từ chối test')
 await review.selectOption('#field-status','ACCEPTED')
 await review.locator('form .check input').check()
 await submit(review)
 console.log('REVIEWER accepted DEVELOPER revision')
 for(const [i,p] of pages.entries()){
   active=p
   let checked=0
   for(const screen of contract.screens.filter(s=>['06','07','08','09','10','12','13','15','16','17','18','19','22'].includes(s.id.slice(-2)))){
     await nav(p,screen.id.slice(-2))
     const ops=screen.ops.filter(k=>!['audit','directDetail','directUpdate','junitHistory','runJunit','junitReports','runJunitBatch','listChoices','previewJunit','geminiStatus'].includes(k))
     for(const [idx,k] of ops.entries()){
       const o=contract.operations[k]
       if((o.method==='GET'&&k!=='projectLogs')||k==='directReview')continue
       await p.locator('.tabbar.operations button').nth(idx).click()
       const f=p.locator('form').filter({hasText:o.id}).first()
       await f.waitFor()
       const blocked=await f.getByText(/Chức năng yêu cầu vai trò/).count()>0
       if(blocked===o.roles.includes(roles[i])||blocked&&!await f.locator('button.primary').isDisabled())failures.push(roles[i]+' '+k)
       checked++
     }
   }
   console.log(roles[i],checked,'permission checks',failures)
 }
 assert.deepEqual(failures,[])
 for(const [i,p] of pages.entries()){
   active=p
   const report=await runApproved(p,3)
   assert(report.rows.some(r=>r.testTitle==='Withdrawal DEVELOPER revised'&&r.revision===2))
   console.log(roles[i],report.report.headSha,'verified three full withdrawal failures')
 }
 }catch(e){console.log((await active.innerText('body')).slice(-850));throw e}
 finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack);process.exitCode=1})
