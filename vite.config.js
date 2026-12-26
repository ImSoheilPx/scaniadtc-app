import {defineConfig} from 'vite';
export default defineConfig({
 base:'./',
 server:{proxy:{'/api':{target:'http://localhost:18080',configure(proxy){proxy.on('proxyReq',req=>req.removeHeader('origin'));}}}},
 build:{target:'es2022'}
});
