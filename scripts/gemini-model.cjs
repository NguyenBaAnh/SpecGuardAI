// The default model has an empty option value and is omitted from alternatives.
async function selectFlashLite(page) {
  const model = 'gemini-3.1-flash-lite'
  const select = page.locator('#gemini-model')
  const option = select.locator('option').filter({hasText: /^(?:Mặc định )?gemini-3\.1-flash-lite$/})
  await option.first().waitFor({state:'attached', timeout:20000})
  const value = await option.first().getAttribute('value')
  if (value !== '' && value !== model) throw Error('Unexpected Gemini model')
  await select.selectOption({value})
}
module.exports = {selectFlashLite}
