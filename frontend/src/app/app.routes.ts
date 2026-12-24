import { Routes } from '@angular/router';
import { Profil } from './pages/profil/profil';
import { Dokumenta } from './pages/dokumenta/dokumenta';
import { Finansije } from './pages/finansije/finansije';
import { Studije } from './pages/studije/studije';
import { MojiPredmeti } from './pages/moji-predmeti/moji-predmeti';
import { PolozeniPredmeti } from './pages/polozeni-predmeti/polozeni-predmeti';
import { NepolozeniPredmeti } from './pages/nepolozeni-predmeti/nepolozeni-predmeti';
import { NoviKorisnik } from './pages/novi-korisnik/novi-korisnik';
import { RasporedIRealizacija } from './pages/raspored-i-realizacija/raspored-i-realizacija';
import { RasporedIspita } from './pages/raspored-ispita/raspored-ispita';
import { PrijavaIspita } from './pages/prijava-ispita/prijava-ispita';
import { PrijavljeniIspiti } from './pages/prijavljeni-ispiti/prijavljeni-ispiti';
import { Studenti } from './pages/studenti/studenti';
import { Osoblje } from './pages/osoblje/osoblje';

export const routes: Routes = [
  { path: '', redirectTo: 'profil', pathMatch: 'full' },
  { path: 'profil', component: Profil },
  { path: 'dokumenta', component: Dokumenta },
  { path: 'finansije', component: Finansije },
  { path: 'studije', component: Studije },
  { path: 'studije/moji-predmeti', component: MojiPredmeti },
  { path: 'ispiti/polozeni', component: PolozeniPredmeti },
  { path: 'ispiti/nepolozeni', component: NepolozeniPredmeti },
  { path: 'administracija/novi-korisnik', component: NoviKorisnik },
  { path: 'raspored-i-realizacija', component: RasporedIRealizacija },
  { path: 'administracija/raspored-ispita', component: RasporedIspita },
  { path: 'ispiti/prijava', component: PrijavaIspita },
  { path: 'ispiti/prijavljeni', component: PrijavljeniIspiti },
  { path: 'administracija/studenti', component: Studenti },
  { path: 'administracija/osoblje', component: Osoblje },
];
