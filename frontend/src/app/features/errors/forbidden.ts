import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { EmptyState } from '../../shared/components/empty-state';

@Component({
  selector: 'app-forbidden',
  imports: [RouterLink, EmptyState],
  templateUrl: './forbidden.html',
})
export class Forbidden {}
