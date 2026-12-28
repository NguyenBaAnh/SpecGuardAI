// Run against localhost with playwright-core on NODE_PATH and Edge installed.
const {chromium}=require('playwright-core')
const {randomUUID}=require('node:crypto')
const assert=require('node:assert/strict')
const key=Date.now(), project='Members UI '+key
const email='member.'+key+'@example.com'
const click=(p,t)=>p.getByRole('button',{name:t,exact:true}).first().click()
const fill=(p,k,v)=>p.locator('#field-'+k).fill(v)
const row=(p,t)=>p.locator('tr').filter({hasText:t})
async function submit(p,status=200){
  const [res]=await Promise.all([p.waitForResponse(r=>['POST','PUT','PATCH','DELETE'].includes(r.request().method())),p.locator('form button.primary').first().click()])
  await res.finished()
  console.log(res.request().method(),res.url().split('/').pop(),res.status())
  assert.equal(res.status(),status)
  await p.locator('form button.primary').filter({hasText:'Đang xử lý'}).first().waitFor({state:'hidden'})
}
async function signup(p,address,name){
  const password='Aa!9'+randomUUID()
  await p.goto('http://localhost:5173/')
  await click(p,'Đăng ký')
  await fill(p,'fullName',name)
  await fill(p,'email',address)
  await fill(p,'password',password)
  await submit(p,201)
  await click(p,'Đăng nhập')
  await fill(p,'email',address)
  await fill(p,'password',password)
  await submit(p)
  await p.getByText('Tạo dự án',{exact:true}).first().waitFor()
}
async function list(p,title){
  await click(p,title)
  await p.locator('form button.primary').first().click()
  await p.getByText(/Kết quả .*bản ghi/).first().waitFor()
}
async function main(){
  const browser=await chromium.launch({channel:'msedge'})
  const a=await browser.newPage(),b=await browser.newPage()
  for(const p of [a,b])p.setDefaultTimeout(6000)
  try{
    await signup(a,'lead.'+key+'@example.com','Lead UI')
    await signup(b,email,'Member UI')
    await click(a,'Tạo dự án')
    await fill(a,'name',project)
    await submit(a,201)
    await list(a,'Danh sách dự án')
    await row(a,project).locator('button').click()
    await a.locator('nav button').filter({hasText:'Thành viên'}).click()
    async function action(title,address,role,status){
      await click(a,title)
      await fill(a,'email',address)
      if(role)await a.selectOption('#field-role',role)
      await submit(a,status)
      if(status>=400)console.log(await a.locator('.notice.error').first().innerText())
    }
    const add='Thêm thành viên'
    await action(add,'unknown.'+key+'@example.com','REVIEWER',404)
    await action(add,email,'REVIEWER',201)
    await action(add,email,'DEVELOPER',409)
    for(const role of ['REVIEWER','DEVELOPER']){
      await list(a,'Danh sách thành viên')
      assert.match(await row(a,email).innerText(),new RegExp(role))
      await list(b,'Danh sách dự án')
      await row(b,project).locator('button').click()
      await b.locator('.workspace').getByText(role,{exact:true}).waitFor()
      console.log('Verified both views',role)
      await row(a,email).locator('button').click()
      if(role==='REVIEWER')await action('Đổi quyền',email,'DEVELOPER',200)
    }
    await click(a,'Xóa thành viên')
    await fill(a,'email',email)
    a.once('dialog',d=>d.dismiss())
    await a.locator('form button.primary').click()
    await list(a,'Danh sách thành viên')
    assert.match(await row(a,email).innerText(),/DEVELOPER/)
    console.log('Verified cancellation')
    if(process.argv.includes('--handover')){
      await action('Đổi quyền',email,'LEAD',200)
      await list(b,'Danh sách dự án')
      await row(b,project).locator('button').click()
      await b.locator('.workspace').getByText('LEAD',{exact:true}).waitFor()
      await b.locator('nav button').filter({hasText:'Thành viên'}).click()
      await click(b,'Xóa thành viên')
      await fill(b,'email',email)
      b.once('dialog',d=>d.accept())
      await submit(b,204)
      await b.locator('.workspace').getByText('Chọn dự án',{exact:true}).waitFor()
      console.log('Verified outgoing lead lost project context')
    }else{
      a.once('dialog',d=>d.accept())
      await action('Xóa thành viên',email,null,204)
    }
    await list(a,'Danh sách thành viên')
    assert.equal(await row(a,email).count(),0)
    await list(b,'Danh sách dự án')
    await b.locator('.workspace').getByText('Chọn dự án',{exact:true}).waitFor()
    assert.equal(await row(b,project).count(),0)
    console.log('Verified removal in both views')
  }catch(e){
    for(const p of [a,b])console.log((await p.innerText('body')).slice(-480))
    throw e
  }finally{await browser.close()}
}
module.exports={signup,submit,click,fill,row,list,key}
if(require.main===module)main().catch(e=>{console.error(e.message);process.exitCode=1})
