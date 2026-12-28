const {chromium}=require('playwright-core')
const {signup,submit,click,fill,row,list,key}=require('./members-ui.cjs')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const roles=['LEAD','DEVELOPER','REVIEWER'],project='JUnit Methods '+key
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
 const modes=['java','zip','paste']
 const items=modes.map(mode=>({p:dev,mode,label:'WalletDemo '+mode}))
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
   await p.locator('.direct article,.direct [role=alert]').first().waitFor({timeout:145000})
   if(await p.locator('.direct [role=alert]').count())throw Error(await p.locator('.direct [role=alert]').innerText())
   console.log(label,await p.locator('.direct article details').first().innerText())
   await click(p,'Mở trong Test Laboratory')
   await p.locator('.lab-test').first().getByText('Sửa test').waitFor()
   const card=p.locator('.lab-test').first()
   assert.equal(await card.getByText('Duyệt test',{exact:true}).count(),p===dev?0:1)
   assert.equal(await card.getByText('Từ chối',{exact:true}).count(),p===dev?0:1)
 }
 async function latest(p,label){
   active=p
   await nav(p,'17');await tab(p,'Lịch sử mã trực tiếp')
   await p.locator('.lab-test').first().getByText('Xem kết quả').click()
   await p.locator('.lab-test h3').first().filter({hasText:label}).waitFor()
 }

 assert(await quota()>=items.length)
 const button=dev.locator('.batch button.primary')
 const card=dev.locator('.lab-test').first()
 const stats=dev.locator('.batch-counts b')
 const selector=dev.locator('.batch select')
 for(const item of items){
   await generate(item)
   const {label,mode}=item
   const ids=[]
   const mixed=['3','2','1','0','66,7%'],green=['3','3','0','0','100%']
   for(const fixed of [false,true]){
     const expected=fixed?0:1
     const code=`@Test void partialWithdrawal(){ assertEquals(40,WalletDemo.remaining(100,60)); }
@Test void fullWithdrawal(){ assertEquals(${expected},WalletDemo.remaining(100,100)); }
@Test void overdraw(){ assertThrows(IllegalArgumentException.class,()->WalletDemo.remaining(100,101)); }`
     await card.getByText('Sửa test').click()
     for(const [k,v] of Object.entries({title:label,code,input:'[[100,60],[100,100],[100,101]]',expected:JSON.stringify([40,expected,'IllegalArgumentException'])}))
       await card.locator('[name='+k+']').fill(v)
     await card.getByText('Lưu phiên bản mới').click()
     await card.locator('h3').filter({hasText:'Chờ duyệt'}).waitFor()
     assert(await button.isDisabled())
     await latest(review,label)
     const candidate=review.locator('.lab-test').first()
     await candidate.getByText('Xem JUnit 5').click()
     assert.equal(await candidate.locator('details pre').first().textContent(),code)
     await candidate.locator('.verify input').check()
     await candidate.getByText('Duyệt test',{exact:true}).click()
     await candidate.locator('h3').filter({hasText:'Đã duyệt'}).waitFor()
     active=dev
     await dev.locator('.lab').getByText('Tải lại',{exact:true}).click()
     await card.locator('h3').filter({hasText:'Đã duyệt'}).waitFor()
     await button.click()
     await dev.locator('.batch [role=status]').filter({hasText:/Hoàn tất.*Mã đã lưu/}).waitFor({timeout:100000})
     const [d]=await Promise.all([dev.waitForEvent('download'),click(dev,'Tải báo cáo JSON')])
     const r=JSON.parse(fs.readFileSync(await d.path(),'utf8'))
     console.log(label,await stats.allTextContents(),r.report.id)
     assert.deepEqual(await stats.allTextContents(),fixed?green:mixed)
     assert.equal(r.report.candidateTotal,1)
     assert.equal(r.total,3)
     assert.equal(r.pass,fixed?3:2)
     assert.equal(r.fail,fixed?0:1)
     assert.equal(r.successPercent,fixed?100:66.7)
     assert.equal(r.rows[0].sourceKind,'SAVED')
     assert.equal(r.rows[0].testTitle,label)
     assert.equal(r.rows[0].summary.methods.length,3)
     assert.equal(r.rows[0].revision,fixed?5:3)
     ids.push(r.report.id)
     const path='demo/direct-'+mode+(fixed?'-pass':'-mixed')
     await d.saveAs(require('path').resolve(path+'.json'))
     if(fixed)await dev.locator('.batch details summary').first().click()
     await dev.locator('.batch').screenshot({path:path+'.png'})
     await click(dev,'Chỉ hiện lỗi và FAIL')
     const text=await dev.locator('.batch').innerText()
     if(!fixed){
       assert(text.includes('fullWithdrawal()')&&!text.includes('partialWithdrawal()')&&!text.includes('overdraw()'))
       assert(text.includes('AssertionFailedError'))
     }else assert(text.includes('Chưa có lỗi.'))
     await click(dev,'Hiện tất cả')
   }
   assert.notEqual(ids[0],ids[1])
   await latest(dev,label)
   await dev.locator('.batch-counts').waitFor()
   assert.equal(await selector.inputValue(),ids[1])
   assert.deepEqual(await stats.allTextContents(),green)
   await selector.selectOption(ids[0])
   await dev.locator('.batch-counts').getByText('66,7%',{exact:true}).waitFor()
   assert.deepEqual(await stats.allTextContents(),mixed)
   console.log(mode,'filter, JSON, both history entries OK')
 }
 console.log('Remaining',await quota())
 }catch(e){console.log((await active.innerText('body')).slice(-1050));throw e}
 finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack);process.exitCode=1})
