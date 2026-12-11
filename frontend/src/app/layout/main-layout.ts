import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

import { ToastContainer } from '../shared/components/toast-container';
import { Footer } from './footer';
import { Navbar } from './navbar';

/** Gabarit commun : barre de navigation, contenu de la page, pied de page. */
@Component({
  selector: 'app-main-layout',
  imports: [RouterOutlet, Navbar, Footer, ToastContainer],
  templateUrl: './main-layout.html',
})
export class MainLayout {}
