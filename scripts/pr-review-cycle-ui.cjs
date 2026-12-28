const {chromium}=require('playwright-core')
const {signup,submit,click,fill,row,list,key}=require('./members-ui.cjs')
const assert=require('node:assert/strict')

const roles=['LEAD','DEVELOPER','REVIEWER'],project='PR1 review cycle '+key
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
   assert.equal(report.fail,1)
   const stats=await p.locator('.batch-counts b').allTextContents()
   console.log('UI JUnit totals',stats)
   assert.deepEqual(stats,['3','2','1','0','66,7%'])
   assert.equal(report.total,3)
   assert.equal(report.pass,2)
   assert.equal(report.successPercent,66.7)
   assert.equal(report.report.candidateTotal,1)
   assert.equal(report.rows[0].summary.methods.length,3)
   await click(p,'Chỉ hiện lỗi và FAIL')
   assert.equal(await p.locator('.batch details div strong.passed').count(),0)
   assert.equal(await p.locator('.batch details div strong.failed').count(),1)
   await click(p,'Hiện tất cả')
   assert.equal(await p.locator('.batch details div strong.passed').count(),2)
   await d.saveAs(require('node:path').resolve('demo/pr1-junit-methods.json'))
   await p.locator('.batch').screenshot({path:'demo/pr1-junit-methods.png'})
   await nav(p,'12')
   await nav(p,'17')
   if(!await p.locator('#field-analysisId').inputValue())await pick(p,'analysisId')
   await p.locator('form button.primary').first().click()
   await p.locator('.batch-counts').waitFor()
   assert.equal(await p.locator('.batch select').inputValue(),report.report.id)
   assert.deepEqual(await p.locator('.batch-counts b').allTextContents(),stats)
   console.log('Saved report verified after reopening')

   return report
}
async function main(){
 const browser=await chromium.launch({channel:'msedge'})
 const pages=await Promise.all(roles.map(()=>browser.newPage()))
 const [lead,dev,review]=pages
 let active=lead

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
   for(const [k,v] of Object.entries({code:'SPEC-'+roles[i],title:'Draft '+roles[i],content:'Withdrawal.remaining allows partial and full withdrawal. Reject overdraft with IllegalArgumentException.'}))await fill(p,k,v)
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
 const pr=dev.locator('#field-prId option').filter({hasText:/NguyenBaAnh\/SpecGuardAI.*#1\b/})
 await pr.waitFor({state:'attached'})
 await dev.selectOption('#field-prId',{label:await pr.textContent()})
 await dev.locator('#field-prId option:checked').filter({hasText:/SpecGuardAI.*#1\b/}).waitFor({state:'attached'})
 await dev.selectOption('#strategy','HYBRID')
 await dev.selectOption('#gemini-model','gemini-3.1-flash-lite',{timeout:20000})
 console.log(await dev.getByText(/lượt nội bộ hôm nay/).innerText())
 await submit(dev,202)
 await dev.getByText(/Phân tích hoàn tất|Phân tích thất bại/).first().waitFor({timeout:150000})
 await dev.getByText(/Phân tích hoàn tất/).first().waitFor()
 const reason='Cần đối chiếu cả rút một phần, rút hết số dư và vượt số dư với AC-01.'
 const title='PR1 - Ba trường hợp rút tiền theo AC-01'
 const code=`@Test void partialWithdrawal() { assertEquals(40, demo.Withdrawal.remaining(100,60)); }
@Test void fullWithdrawal() { assertEquals(0, demo.Withdrawal.remaining(100,100)); }
@Test void overdraw() { assertThrows(IllegalArgumentException.class, () -> demo.Withdrawal.remaining(100,101)); }`
 async function tests(p){
   active=p
   await nav(p,'12');await tab(p,'Kết quả phân tích');await pick(p,'analysisId')
   await p.locator('form button.primary').click()
   await p.locator('.context-strip').getByText('CURRENT').waitFor()
   await nav(p,'17')
   await p.locator('form button.primary').click()
   await p.locator('.batch').waitFor()
   await p.locator('tbody tr button').first().waitFor()
 }
 const batch=p=>p.locator('.batch button.primary')
 await tests(review)
 const count=await review.locator('tbody tr button').count()
 console.log('AI candidates',count,await review.locator('tbody').first().innerText())
 await row(review,'PENDING').first().locator('button').click()
 console.log('Original JUnit',await review.locator('pre.code').first().innerText())
 await tab(review,'Xác nhận / từ chối test')
 await review.locator('#field-testId option:checked:not([value=""])').waitFor({state:'attached'})
 await review.selectOption('#field-status','REJECTED')
 await review.locator('form button.primary').click()
 await review.getByText('Hãy ghi lý do từ chối.',{exact:true}).waitFor()
 await fill(review,'reason',reason)
 await submit(review)
 await tests(dev)
 assert(await batch(dev).isDisabled())
 await row(dev,'REJECTED').first().locator('button').click()
 await dev.locator('p.notice').filter({hasText:reason}).first().waitFor()
 await tab(dev,'Tạo revision mới')
 await dev.locator('#field-testId option:checked:not([value=""])').waitFor({state:'attached'})
 await dev.locator('form p.notice').filter({hasText:reason}).waitFor()
 await fill(dev,'title',title);await fill(dev,'code',code)
 await fill(dev,'data',JSON.stringify([{input:{balance:100,amount:60},expected:40},{input:{balance:100,amount:100},expected:0},{input:{balance:100,amount:101},exceptionType:'IllegalArgumentException'}].map(d=>({...d,needsConfirmation:true}))))
 await dev.locator('form .check input').check()
 await dev.locator('form').getByText('Lưu và gửi duyệt lại').waitFor()
 await submit(dev,201)
 await tab(dev,'Xác nhận / từ chối test')
 assert(await dev.locator('form button.primary').isDisabled())
 await tests(review)
 await row(review,title).filter({hasText:'PENDING'}).locator('button').click()
 assert(await batch(review).isDisabled())
 assert.equal(await review.locator('pre.code').first().textContent(),code)
 await tab(review,'Xác nhận / từ chối test')
 await review.locator('#field-testId option:checked').filter({hasText:title}).waitFor({state:'attached'})
 await review.locator('form p.notice').filter({hasText:reason}).waitFor()
 assert.equal(await review.inputValue('#field-If-Match'),'"2"')
 assert.equal(await review.inputValue('#field-revision'),'2')
 await review.selectOption('#field-status','ACCEPTED')
 await review.locator('form .check input').check()
 await submit(review)
 await tests(dev)
 await row(dev,title).filter({hasText:'ACCEPTED'}).locator('button').click()
 await tab(dev,'Lịch sử revision')
 await dev.locator('form button.primary').click()
 await dev.locator('tbody tr').filter({hasText:'Cần đối chiếu'}).first().waitFor()
 console.log('Rejected revision',await dev.locator('tbody tr').filter({hasText:'Cần đối chiếu'}).first().innerText())
 const report=await runApproved(dev,1)
 assert.equal(report.rows[0].revision,2)
 assert.equal(report.rows[0].testTitle,title)
 assert.equal(report.rows[0].sourceKind,'GITHUB')
 console.log('Commit',report.report.headSha,report.rows[0].details.slice(0,650))
 assert.match(report.rows[0].details,/2 tests successful/)
 console.log('PR workflow OK',count-1,'unapproved candidates excluded')
 }catch(e){console.log((await active.innerText('body')).slice(-850));throw e}
 finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack);process.exitCode=1})
