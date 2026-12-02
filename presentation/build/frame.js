const sharp = require('sharp');
const S = '../screens/', A = '../assets/';
async function rounded(buf, w, h, r) {
  const mask = Buffer.from(`<svg width="${w}" height="${h}"><rect width="${w}" height="${h}" rx="${r}" ry="${r}"/></svg>`);
  return sharp(buf).resize(w, h).composite([{ input: mask, blend: 'dest-in' }]).png().toBuffer();
}
async function phone(src, dst, w = 560, bezel = 8, radius = 64) {
  const meta = await sharp(S + src).metadata();
  const h = Math.round(meta.height * w / meta.width);
  const screen = await rounded(await sharp(S + src).resize(w, h).toBuffer(), w, h, radius);
  const W = w + 2 * bezel, H = h + 2 * bezel;
  const body = Buffer.from(`<svg width="${W}" height="${H}"><rect width="${W}" height="${H}" rx="${radius + bezel}" fill="#161A19"/></svg>`);
  await sharp(body).composite([{ input: screen, left: bezel, top: bezel }]).png().toFile(A + dst);
  console.log(dst, W, H);
}
(async () => {
  for (const n of ['01_news','02_source_switcher','03_article','05_scan_ocr','06_share_picker','07_shared_article_annotate','09_groups','10_new_group_friends','11_contacts'])
    await phone(n + '.png', n + '_phone.png');
  const card = await sharp(S + '08_group_chat_card.png').extract({ left: 40, top: 1735, width: 1000, height: 450 }).resize(900).toBuffer();
  const cm = await sharp(card).metadata();
  await sharp(await rounded(card, cm.width, cm.height, 36)).toFile(A + 'chat_card.png'); console.log('card', cm.width, cm.height);
  const photo = await sharp(A + 'printed_page.jpg').resize(900, 900).toBuffer();
  await sharp(await rounded(photo, 900, 900, 40)).toFile(A + 'printed_page.png'); console.log('photo ok');
})();
