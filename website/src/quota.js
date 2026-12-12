import { mount } from 'svelte';
import './app.css';
import Quota from './Quota.svelte';

const app = mount(Quota, {
  target: document.getElementById('app'),
});

export default app;
