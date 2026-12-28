const {chromium}=require('playwright-core')
const {signup,submit,click,fill,row,list,key}=require('./members-ui.cjs')
const assert=require('node:assert/strict')
const roles=['LEAD','DEVELOPER','REVIEWER'],project='Review cycle '+key
const email=r=>r.toLowerCase()+'.roles.'+key+'@example.com'
const nav=async(p,n)=>{await p.locator('nav button').filter({hasText:new RegExp('^'+n)}).click();await p.locator('.tabbar.operations').waitFor()}
const tab=(p,t)=>p.locator('.tabbar').getByText(t,{exact:true}).click()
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
 }
 async function input(item){
   const {p,mode,label}=item;active=p
   await nav(p,'08');await tab(p,'Nhập mã trực tiếp')
   if(mode==='paste'){
     await click(p,'Dán mã')
     await p.locator('.direct textarea').first().fill(require('fs').readFileSync('demo/WalletDemo.java','utf8'))
   }else await p.setInputFiles('.direct input[type=file]','demo/WalletDemo.'+mode)
   await p.locator('.direct textarea[rows="3"]').fill(label+' | WalletDemo.remaining(100,100) phải trả về 0 khi rút toàn bộ số dư. Chỉ cần một test JUnit 5 cho trường hợp này.')
   await p.locator('.direct .verify input').check()
   await click(p,'Xem trước')
   await p.locator('.direct pre').filter({hasText:'WalletDemo.java'}).waitFor()
   console.log(label,'preview OK')
 }
 async function quota(){
   await nav(lead,'12');await tab(lead,'Phân tích PR');await lead.selectOption('#strategy','HYBRID')
   const v=await lead.getByText(/lượt nội bộ hôm nay/).innerText({timeout:25000})
   console.log(v,await lead.locator('#gemini-model').innerText())
   return Number(v.match(/\d+/)[0])
 }
 async function generate(item){
   const {p,label}=item
   await input(item)
   if(await p.locator('#gemini-model').count())await p.selectOption('#gemini-model','gemini-3.1-flash-lite',{timeout:20000})
   await click(p,'Phân tích và sinh test')
   await p.locator('.direct article,.direct [role=alert]').first().waitFor({timeout:135000})
   if(await p.locator('.direct [role=alert]').count())throw Error(await p.locator('.direct [role=alert]').innerText())
   console.log(label,await p.locator('.direct article details').first().innerText())
   await click(p,'Mở trong Test Laboratory')
   await p.locator('.lab-test').first().getByText('Sửa test').waitFor()
   const card=p.locator('.lab-test').first()
   assert.equal(await card.getByText('Duyệt test',{exact:true}).count(),p===dev?0:1)
   assert.equal(await card.getByText('Từ chối',{exact:true}).count(),p===dev?0:1)
 }
 const title='WalletDemo - rút hết số dư và rút vượt hạn mức'
 const reason='Bổ sung kiểm tra rút vượt số dư và xác nhận IllegalArgumentException.'
 const code=`@Test void withdrawFullBalance() {
   assertEquals(0, WalletDemo.remaining(100,100));
 }
 @Test void rejectOverdraft() {
   assertThrows(IllegalArgumentException.class, () -> WalletDemo.remaining(100,101));
 }`
 const card=p=>p.locator('.lab-test').first()
 const batch=p=>p.locator('.batch button.primary')
 async function state(p,version,status){
   active=p
   await card(p).locator('h3').filter({hasText:status}).waitFor()
   await card(p).locator('small').first().filter({hasText:'Phiên bản '+version+' ·'}).waitFor()
   console.log('v'+version,await card(p).locator('small').first().innerText(),status)
 }
 async function refresh(p){
   active=p
   await p.locator('.lab').getByText('Tải lại',{exact:true}).click()
 }
 assert(await quota()>0)
 await generate({p:dev,mode:'java',label:'Kiểm thử rút hết số dư'})
 await state(dev,1,'Chờ duyệt')
 assert(await batch(dev).isDisabled())
 active=review
 await nav(review,'17');await tab(review,'Lịch sử mã trực tiếp')
 await card(review).getByText('Xem kết quả').click()
 await state(review,1,'Chờ duyệt')
 const reject=card(review).getByRole('button',{name:'Từ chối',exact:true})
 assert(await reject.isDisabled())
 await card(review).getByLabel('Lý do từ chối').fill('  ')
 assert(await reject.isDisabled())
 await card(review).getByLabel('Lý do từ chối').fill(reason)
 await reject.click()
 await state(review,2,'Đã từ chối')
 assert(await batch(review).isDisabled())
 await refresh(dev)
 await state(dev,2,'Đã từ chối')
 await card(dev).getByText(reason,{exact:false}).first().waitFor()
 assert(await batch(dev).isDisabled())
 assert.equal(await card(dev).getByText('Chạy JUnit',{exact:true}).count(),0)
 await card(dev).getByText('Sửa test').click()
 for(const [name,value] of Object.entries({title,code,input:'[[100,100],[100,101]]',expected:'[0,"IllegalArgumentException"]'}))
   await card(dev).locator('[name='+name+']').fill(value)
 await card(dev).getByText('Lưu và gửi duyệt lại').click()
 await state(dev,3,'Chờ duyệt')
 assert(await batch(dev).isDisabled())
 assert.equal(await card(dev).getByText('Duyệt test',{exact:true}).count(),0)
 await refresh(review)
 await state(review,3,'Chờ duyệt')
 await card(review).locator('.notice').filter({hasText:reason}).waitFor()
 await card(review).getByText('Xem JUnit 5').click()
 assert.equal(await card(review).locator('details pre').first().textContent(),code)
 const approve=card(review).getByRole('button',{name:'Duyệt test',exact:true})
 assert(await approve.isDisabled())
 await card(review).locator('.verify input').check()
 await approve.click()
 await state(review,4,'Đã duyệt')
 await refresh(dev)
 await state(dev,4,'Đã duyệt')
 await card(dev).locator('summary').filter({hasText:'Phiên bản trước'}).click()
 await card(dev).getByText(reason,{exact:false}).first().waitFor()
 await batch(dev).click()
 await dev.locator('.batch [role=status]').filter({hasText:/Hoàn tất/}).waitFor({timeout:120000})
 const [d]=await Promise.all([dev.waitForEvent('download'),click(dev,'Tải báo cáo JSON')])
 const report=JSON.parse(require('fs').readFileSync(await d.path(),'utf8'))
 console.log(await dev.innerText('.batch-counts'),report.rows[0].details.slice(-650))
 assert.equal(report.rows.length,1)
 assert.equal(report.rows[0].testTitle,title)
 assert.equal(report.rows[0].revision,4)
 assert.equal(report.rows[0].sourceKind,'SAVED')
 assert.equal(report.pass,1)
 assert.match(report.rows[0].details,/2 tests successful/)
 await d.saveAs(require('path').resolve('demo/review-cycle.json'))
 console.log('Review cycle passed')
 }catch(e){console.log((await active.innerText('body')).slice(-850));throw e}
 finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack);process.exitCode=1})
