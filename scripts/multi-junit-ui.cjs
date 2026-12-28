const {chromium}=require('playwright-core')
const {signup,submit,click,fill,row,list,key}=require('./members-ui.cjs')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const roles=['LEAD','DEVELOPER','REVIEWER'],project='JUnit Multi '+key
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
   await p.locator('.direct textarea[rows="3"]').fill(label+' | Ba tiêu chí cần ba test độc lập (3 phần tử riêng trong tests). AC1 rút một phần trả về số dư còn lại. AC2 rút toàn bộ trả về 0. AC3 rút vượt số dư ném IllegalArgumentException.')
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

 assert(await quota()>0)
 await generate({p:dev,mode:'java',label:'WalletDemo'})
 const cards=dev.locator('.lab-test')
 console.log('Candidates',await cards.count())
 assert(await cards.count()>=3)
 const stats=dev.locator('.batch-counts b')
 const batch=dev.locator('.batch')
 const ids=[]
 const names=['A - Rút một phần','B - Rút đúng số dư','C - Kiểm tra hạn mức']
 const expectedTotals=[['9','6','3','0','66,7%'],['9','9','0','0','100%']]
 for(let round=0;round<2;round++){
   const amounts=[[10,60],[100,50,1],[101,0,99,90]]
   const specs=amounts.map((values,i)=>{
     const expected=values.map((n,j)=>n>100||n===0?'IllegalArgumentException':100-n+(!round&&j>=2?1:0))
     const code=values.map((n,j)=>{
       const call='WalletDemo.remaining(100,'+n+')'
       const check=typeof expected[j]==='number'?'assertEquals('+expected[j]+','+call+');':'assertThrows(IllegalArgumentException.class,()->'+call+');'
       return (i===0&&j===0?'@DisplayName("Rút một phần") ':'')+'@Test void withdrawal'+i+'_'+j+'(){ '+check+' }'
     }).join('\n')
     return {title:names[i],code,input:JSON.stringify(values.map(n=>[100,n])),expected:JSON.stringify(expected)}
   })
   for(let i=round;i<3;i++){
     const card=cards.nth(i)
     await card.getByText('Sửa test').click()
     for(const [k,v] of Object.entries(specs[i]))await card.locator('[name='+k+']').fill(v)
     await card.getByText('Lưu phiên bản mới').click()
     await card.locator('h3').filter({hasText:names[i]}).filter({hasText:'Chờ duyệt'}).waitFor()
     assert.equal(await card.getByText('Duyệt test',{exact:true}).count(),0)
   }
   await latest(review,names[0])
   for(let i=round;i<3;i++){
     const card=review.locator('.lab-test').nth(i)
     await card.getByText('Xem JUnit 5').click()
     assert.equal(await card.locator('details pre').first().textContent(),specs[i].code)
     await card.locator('.verify input').check()
     await card.getByText('Duyệt test',{exact:true}).click()
     await card.locator('h3').filter({hasText:'Đã duyệt'}).waitFor()
   }
   active=dev
   await dev.locator('.lab').getByText('Tải lại',{exact:true}).click()
   await cards.nth(2).locator('h3').filter({hasText:'Đã duyệt'}).waitFor()
   assert.equal(await cards.locator('h3').filter({hasText:'Đã duyệt'}).count(),3)
   await batch.locator('button.primary').click()
   await batch.locator('[role=status]').filter({hasText:/Hoàn tất.*3\/3.*Mã đã lưu/}).waitFor({timeout:150000})
   const [d]=await Promise.all([dev.waitForEvent('download'),click(dev,'Tải báo cáo JSON')])
   const r=JSON.parse(fs.readFileSync(await d.path(),'utf8'))
   const path='demo/multi-junit-'+(round?'pass':'mixed')
   await d.saveAs(require('path').resolve(path+'.json'))
   console.log('Totals',await stats.allTextContents(),r.rows.map(x=>[x.testTitle,x.revision,x.summary.pass,x.summary.fail,x.summary.methods.length]))
   ids.push(r.report.id)
   assert.deepEqual(await stats.allTextContents(),expectedTotals[round])
   assert.equal(r.report.candidateTotal,3)
   assert.equal(r.rows.length,3)
   assert.deepEqual([r.total,r.pass,r.fail,r.errors,r.successPercent],round?[9,9,0,0,100]:[9,6,3,0,66.7])
   for(const [i,name] of names.entries()){
     const x=r.rows.find(t=>t.testTitle===name)
     assert.equal(x.revision,round&&i>0?5:3)
     assert.equal(x.sourceKind,'SAVED')
     assert.equal(x.summary.methods.length,2+i)
     assert.equal(x.summary.pass,round?2+i:2)
     assert.equal(x.summary.fail,round?0:i)
   }
   await batch.screenshot({path:path+'.png'})
   await click(dev,'Chỉ hiện lỗi và FAIL')
   assert.equal(await batch.locator('details').count(),round?0:2)
   assert.equal(await batch.locator('strong.failed').count(),round?0:3)
   assert.equal(await batch.locator('strong.passed').count(),0)
   if(round)assert((await batch.innerText()).includes('Chưa có lỗi.'))
   else await batch.screenshot({path:'demo/multi-junit-failures.png'})
   await click(dev,'Hiện tất cả')
 }
 assert.notEqual(ids[0],ids[1])
 await latest(dev,names[0])
 await stats.first().waitFor()
 assert.equal(await batch.locator('select').inputValue(),ids[1])
 assert.deepEqual(await stats.allTextContents(),expectedTotals[1])
 await batch.locator('select').selectOption(ids[0])
 await batch.getByText('66,7%',{exact:true}).waitFor()
 assert.deepEqual(await stats.allTextContents(),expectedTotals[0])
 console.log('Verified history, JSON and filters for both batches')
 }catch(e){console.log((await active.innerText('body')).slice(-950));throw e}
 finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack);process.exitCode=1})
