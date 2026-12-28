const {chromium}=require('playwright-core')
const {signup,submit,click,fill,row,list,key}=require('./members-ui.cjs')
const assert=require('node:assert/strict')
const contract=require('../frontend/src/contract.json')
const roles=['LEAD','DEVELOPER','REVIEWER'],project='Direct UI '+key
const email=r=>r.toLowerCase()+'.roles.'+key+'@example.com'
const nav=async(p,n)=>{await p.locator('nav button').filter({hasText:new RegExp('^'+n)}).click();await p.locator('.tabbar.operations').waitFor()}
const tab=(p,t)=>p.locator('.tabbar').getByText(t,{exact:true}).click()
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
 }
 const modes=['java','zip','paste']
 const regression=process.argv.includes('--assertion-regression')
 const items=pages.flatMap((p,i)=>modes.map(mode=>({p,i,mode,label:roles[i]+' '+mode}))).filter(x=>!regression||x.p===review&&x.mode==='paste')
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
   await card.getByText('Sửa test').click()
   await card.locator('[name=title]').fill(label)
   if(regression){
     await card.locator('[name=code]').fill('assertEquals(0, WalletDemo.remaining(100, 100));')
     await card.locator('[name=input]').fill('{"balance":100,"amount":100}')
     await card.locator('[name=expected]').fill('0')
   }
   await card.getByText('Lưu phiên bản mới').click()
   await card.locator('h3').filter({hasText:label}).waitFor()
   console.log(label,'edit OK')
 }

 const remaining=await quota()
 if(remaining<items.length)throw Error('Not enough quota')
 const rl=require('node:readline/promises').createInterface({input:process.stdin,output:process.stdout})
 async function latest(p,label){
   active=p
   await nav(p,'17');await tab(p,'Lịch sử mã trực tiếp')
   await p.locator('.lab-test').first().getByText('Xem kết quả').click()
   await p.locator('.lab-test h3').first().filter({hasText:label}).waitFor()
 }
 const results=[]
 try{
 for(const item of items){
   const {p,label}=item
   await generate(item)
   const card=p.locator('.lab-test').first()
   const code=await card.locator('details pre').first().textContent()
   assert.equal(await card.getByText('Chạy JUnit',{exact:true}).count(),0)
   if(p===dev){
     assert(await p.locator('.batch button.primary').isDisabled())
     assert.equal(await card.getByText('Duyệt test',{exact:true}).count(),0)
     assert.equal(await card.getByText('Từ chối',{exact:true}).count(),0)
     await latest(review,label)
   }
   const approver=p===dev?review:p
   const test=approver.locator('.lab-test').first()
   assert.equal(await test.locator('details pre').first().textContent(),code)
   console.log('Revision to approve',code)
   const answer=await rl.question('Check the displayed JUnit above. Type approve to run or skip: ')
   if(answer.trim()!=='approve'){console.log('Skipped',label);continue}
   await test.locator('.verify input').check()
   await test.getByText('Duyệt test',{exact:true}).click()
   await test.locator('h3').filter({hasText:'Đã duyệt'}).waitFor()
   active=p
   if(p===dev)await p.locator('.lab').getByText('Tải lại',{exact:true}).click()
   await card.locator('h3').filter({hasText:'Đã duyệt'}).waitFor()
   await click(p,'Chạy tất cả test đã duyệt')
   await p.locator('.batch [role=status]').filter({hasText:/Hoàn tất/}).waitFor({timeout:100000})
   const [d]=await Promise.all([p.waitForEvent('download'),click(p,'Tải báo cáo JSON')])
   const report=JSON.parse(require('fs').readFileSync(await d.path(),'utf8'))
   console.log(label,report.pass,report.fail,report.errors,report.rows[0].sourceKind)
   assert.equal(report.rows[0].testTitle,label)
   assert.equal(report.rows[0].sourceKind,'SAVED')
   if(report.pass!==1)console.log(report.rows[0].details.slice(0,600))
   if(regression)await d.saveAs(require('node:path').resolve('demo/reviewer-paste-regression.json'))
   results.push({label,pass:report.pass,fail:report.fail,errors:report.errors})
 }
 console.table(results)
 console.log('Remaining',await quota())
 assert.equal(results.filter(x=>x.pass===1).length,items.length)
 }finally{rl.close()}
 }catch(e){console.log((await active.innerText('body')).slice(-550));throw e}
 finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack);process.exitCode=1})
